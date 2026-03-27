variable "project_name" {
  description = "Nombre del proyecto"
  type        = string
  default     = "banking-core-platform"
}

variable "aws_region" {
  description = "Región AWS"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Entorno de despliegue"
  type        = string
  validation {
    condition     = contains(["dev", "staging", "prod"], var.environment)
    error_message = "El entorno debe ser: dev, staging o prod."
  }
}

variable "db_instance_class" {
  description = "Clase de instancia RDS"
  type        = string
  default     = "db.t3.micro"
}

variable "db_username" {
  description = "Usuario de base de datos"
  type        = string
  sensitive   = true
}

variable "db_password" {
  description = "Contraseña de base de datos (usar Secrets Manager en producción)"
  type        = string
  sensitive   = true
}

variable "acm_certificate_arn" {
  description = "ARN del certificado TLS en ACM"
  type        = string
}

variable "ecr_registry" {
  description = "URL del registro ECR"
  type        = string
}
