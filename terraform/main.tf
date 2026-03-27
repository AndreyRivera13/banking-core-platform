# =============================================================================
# banking-core-platform — Infraestructura AWS con Terraform
# Cubre competencia: DevSecOps + IaC
# =============================================================================

terraform {
  required_version = ">= 1.7.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
  backend "s3" {
    bucket = "banking-terraform-state"
    key    = "banking-core-platform/terraform.tfstate"
    region = "us-east-1"
  }
}

provider "aws" {
  region = var.aws_region
}

# ─── VPC ─────────────────────────────────────────────────────────────────────
module "vpc" {
  source  = "terraform-aws-modules/vpc/aws"
  version = "~> 5.0"

  name = "${var.project_name}-vpc"
  cidr = "10.0.0.0/16"

  azs             = ["${var.aws_region}a", "${var.aws_region}b"]
  private_subnets = ["10.0.1.0/24", "10.0.2.0/24"]
  public_subnets  = ["10.0.101.0/24", "10.0.102.0/24"]

  enable_nat_gateway = true
  single_nat_gateway = true   # Costo optimizado para demo

  tags = local.common_tags
}

# ─── ECS CLUSTER (Fargate — sin gestionar EC2) ───────────────────────────────
resource "aws_ecs_cluster" "banking" {
  name = "${var.project_name}-cluster"

  setting {
    name  = "containerInsights"
    value = "enabled"
  }

  tags = local.common_tags
}

# ─── RDS PostgreSQL (Gestionado) ─────────────────────────────────────────────
resource "aws_db_instance" "postgres" {
  identifier        = "${var.project_name}-postgres"
  engine            = "postgres"
  engine_version    = "15.6"
  instance_class    = var.db_instance_class
  allocated_storage = 20
  storage_encrypted = true   # OWASP A02 - Cryptographic Failures

  db_name  = "banking_master"
  username = var.db_username
  password = var.db_password   # Viene de AWS Secrets Manager via data source

  vpc_security_group_ids = [aws_security_group.rds.id]
  db_subnet_group_name   = aws_db_subnet_group.main.name

  backup_retention_period = 7
  skip_final_snapshot     = false
  deletion_protection     = var.environment == "prod"

  tags = local.common_tags
}

resource "aws_db_subnet_group" "main" {
  name       = "${var.project_name}-db-subnet"
  subnet_ids = module.vpc.private_subnets
  tags       = local.common_tags
}

# ─── ElastiCache Redis ───────────────────────────────────────────────────────
resource "aws_elasticache_replication_group" "redis" {
  replication_group_id = "${var.project_name}-redis"
  description          = "Redis para caché bancario"

  node_type            = "cache.t3.micro"
  num_cache_clusters   = 2   # Alta disponibilidad
  automatic_failover_enabled = true

  at_rest_encryption_enabled = true   # OWASP A02
  transit_encryption_enabled = true

  subnet_group_name  = aws_elasticache_subnet_group.redis.name
  security_group_ids = [aws_security_group.redis.id]

  tags = local.common_tags
}

resource "aws_elasticache_subnet_group" "redis" {
  name       = "${var.project_name}-redis-subnet"
  subnet_ids = module.vpc.private_subnets
}

# ─── MSK (Managed Kafka) ─────────────────────────────────────────────────────
resource "aws_msk_cluster" "kafka" {
  cluster_name           = "${var.project_name}-kafka"
  kafka_version          = "3.6.0"
  number_of_broker_nodes = 2

  broker_node_group_info {
    instance_type   = "kafka.t3.small"
    client_subnets  = module.vpc.private_subnets
    security_groups = [aws_security_group.kafka.id]

    storage_info {
      ebs_storage_info {
        volume_size = 20
      }
    }
  }

  encryption_info {
    encryption_in_transit {
      client_broker = "TLS"
      in_cluster    = true
    }
  }

  tags = local.common_tags
}

# ─── DocumentDB (MongoDB compatible) ─────────────────────────────────────────
resource "aws_docdb_cluster" "mongodb" {
  cluster_identifier      = "${var.project_name}-docdb"
  engine                  = "docdb"
  master_username         = var.db_username
  master_password         = var.db_password
  db_subnet_group_name    = aws_docdb_subnet_group.main.name
  vpc_security_group_ids  = [aws_security_group.docdb.id]
  storage_encrypted       = true
  backup_retention_period = 7

  tags = local.common_tags
}

resource "aws_docdb_cluster_instance" "mongodb" {
  count              = 2
  identifier         = "${var.project_name}-docdb-${count.index}"
  cluster_identifier = aws_docdb_cluster.mongodb.id
  instance_class     = "db.t3.medium"
}

resource "aws_docdb_subnet_group" "main" {
  name       = "${var.project_name}-docdb-subnet"
  subnet_ids = module.vpc.private_subnets
}

# ─── ALB (Application Load Balancer) ─────────────────────────────────────────
resource "aws_lb" "main" {
  name               = "${var.project_name}-alb"
  internal           = false
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb.id]
  subnets            = module.vpc.public_subnets

  tags = local.common_tags
}

resource "aws_lb_listener" "https" {
  load_balancer_arn = aws_lb.main.arn
  port              = "443"
  protocol          = "HTTPS"
  ssl_policy        = "ELBSecurityPolicy-TLS13-1-2-2021-06"
  certificate_arn   = var.acm_certificate_arn

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.gateway.arn
  }
}

resource "aws_lb_listener" "http_redirect" {
  load_balancer_arn = aws_lb.main.arn
  port              = "80"
  protocol          = "HTTP"

  default_action {
    type = "redirect"
    redirect {
      port        = "443"
      protocol    = "HTTPS"
      status_code = "HTTP_301"
    }
  }
}

# ─── ECS SERVICES (uno por microservicio) ────────────────────────────────────
locals {
  services = {
    "ms-api-gateway"          = { port = 8080, cpu = 512,  memory = 1024 }
    "ms-account-service"      = { port = 8081, cpu = 512,  memory = 1024 }
    "ms-transaction-service"  = { port = 8082, cpu = 1024, memory = 2048 }
    "ms-loan-service"         = { port = 8083, cpu = 512,  memory = 1024 }
    "ms-fraud-service"        = { port = 8084, cpu = 1024, memory = 2048 }
    "ms-notification-service" = { port = 8085, cpu = 256,  memory = 512  }
  }

  common_tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "Terraform"
  }
}

resource "aws_ecs_task_definition" "services" {
  for_each = local.services

  family                   = "${var.project_name}-${each.key}"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = each.value.cpu
  memory                   = each.value.memory
  execution_role_arn       = aws_iam_role.ecs_execution.arn
  task_role_arn            = aws_iam_role.ecs_task.arn

  container_definitions = jsonencode([{
    name  = each.key
    image = "${var.ecr_registry}/${each.key}:latest"
    portMappings = [{
      containerPort = each.value.port
      protocol      = "tcp"
    }]
    environment = [
      { name = "SPRING_PROFILES_ACTIVE", value = var.environment },
      { name = "DB_HOST",                value = aws_db_instance.postgres.address },
      { name = "REDIS_HOST",             value = aws_elasticache_replication_group.redis.primary_endpoint_address },
      { name = "KAFKA_BOOTSTRAP_SERVERS",value = aws_msk_cluster.kafka.bootstrap_brokers_tls },
      { name = "MONGODB_URI",            value = "mongodb://${aws_docdb_cluster.mongodb.endpoint}:27017" }
    ]
    secrets = [
      { name = "DB_PASSWORD",  valueFrom = aws_secretsmanager_secret.db_password.arn },
      { name = "JWT_SECRET",   valueFrom = aws_secretsmanager_secret.jwt_secret.arn }
    ]
    logConfiguration = {
      logDriver = "awslogs"
      options = {
        "awslogs-group"         = "/ecs/${var.project_name}/${each.key}"
        "awslogs-region"        = var.aws_region
        "awslogs-stream-prefix" = "ecs"
      }
    }
    healthCheck = {
      command     = ["CMD-SHELL", "wget -qO- http://localhost:${each.value.port}/actuator/health || exit 1"]
      interval    = 30
      timeout     = 10
      retries     = 3
      startPeriod = 60
    }
  }])

  tags = local.common_tags
}

resource "aws_ecs_service" "services" {
  for_each = local.services

  name            = each.key
  cluster         = aws_ecs_cluster.banking.id
  task_definition = aws_ecs_task_definition.services[each.key].arn
  desired_count   = var.environment == "prod" ? 2 : 1
  launch_type     = "FARGATE"

  network_configuration {
    subnets          = module.vpc.private_subnets
    security_groups  = [aws_security_group.ecs_services.id]
    assign_public_ip = false
  }

  deployment_minimum_healthy_percent = 100
  deployment_maximum_percent         = 200

  tags = local.common_tags
}

# ─── SECRETS MANAGER ─────────────────────────────────────────────────────────
resource "aws_secretsmanager_secret" "db_password" {
  name = "${var.project_name}/db-password"
  tags = local.common_tags
}

resource "aws_secretsmanager_secret" "jwt_secret" {
  name = "${var.project_name}/jwt-secret"
  tags = local.common_tags
}
