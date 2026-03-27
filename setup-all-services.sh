#!/bin/bash
# =============================================================================
# banking-core-platform — Setup completo con scaffold de Bancolombia
# Ejecutar desde la carpeta raíz: bash setup-all-services.sh
# Requiere: Java 17+, Gradle 9.2.1+
# =============================================================================

set -e
BASE_DIR=$(pwd)
PLUGIN_VERSION="4.3.0"
PACKAGE="co.com.banking"

echo "============================================================"
echo " Banking Core Platform — Scaffold Bancolombia v${PLUGIN_VERSION}"
echo "============================================================"

# ─── Función helper ──────────────────────────────────────────────────────────
scaffold_service() {
  local SERVICE=$1
  local NAME=$2
  echo ""
  echo ">>> Generando $SERVICE ..."
  mkdir -p "$BASE_DIR/$SERVICE"
  cd "$BASE_DIR/$SERVICE"

  # build.gradle base con el plugin
  cat > build.gradle <<EOF
plugins {
    id 'co.com.bancolombia.cleanArchitecture' version '${PLUGIN_VERSION}'
}
EOF

  gradle wrapper --gradle-version=9.2.1 -q
  ./gradlew ca --package=${PACKAGE}.${NAME,,} --type=reactive --name=${NAME} --lombok=true --java-version=21 -q
  echo "    [OK] Estructura base generada"
}

# =============================================================================
# 1. MS-API-GATEWAY
# Competencias: Patrones tolerancia a fallos (CircuitBreaker, Retry, RateLimit)
# Entry point: webflux  |  Driven adapters: redis (rate limiting)
# =============================================================================
scaffold_service "ms-api-gateway" "ApiGateway"
cd "$BASE_DIR/ms-api-gateway"
./gradlew gep --type=webflux --authorization=true -q
./gradlew gda --type=redis --mode=template -q
./gradlew gda --type=restconsumer --url=http://ms-account-service:8081 -q
echo "    [OK] ms-api-gateway: webflux + redis + restconsumer"

# =============================================================================
# 2. MS-ACCOUNT-SERVICE
# Competencias: Paradigma Reactivo, Caché (todas las estrategias), NoSQL CAP
# Entry point: webflux  |  Driven adapters: r2dbc, redis, mongodb
# =============================================================================
scaffold_service "ms-account-service" "Account"
cd "$BASE_DIR/ms-account-service"
./gradlew gep --type=webflux --authorization=true -q
./gradlew gda --type=r2dbc -q
./gradlew gda --type=redis --mode=template -q
./gradlew gda --type=mongodb -q
./gradlew gm --name=Account -q
./gradlew gm --name=Balance -q
./gradlew guc --name=ManageAccount -q
./gradlew guc --name=CacheStrategy -q
echo "    [OK] ms-account-service: webflux + r2dbc + redis + mongodb + models"

# =============================================================================
# 3. MS-TRANSACTION-SERVICE
# Competencias: SQL TCL (SAVEPOINT, ROLLBACK), Stored Procs, SOAP servidor+cliente
# Entry point: webflux + generic(soap-server)  |  Driven adapters: jpa, redis
# =============================================================================
scaffold_service "ms-transaction-service" "Transaction"
cd "$BASE_DIR/ms-transaction-service"
./gradlew gep --type=webflux --authorization=true -q
./gradlew gep --type=generic --name=SoapEndpoint -q
./gradlew gda --type=jpa -q
./gradlew gda --type=redis --mode=template -q
./gradlew gda --type=restconsumer --url=http://external-bank-legacy:8090/ws -q
./gradlew gm --name=Transaction -q
./gradlew gm --name=TransactionStatus -q
./gradlew guc --name=ExecuteTransfer -q
./gradlew guc --name=ValidateTransaction -q
echo "    [OK] ms-transaction-service: webflux + soap + jpa + redis + models"

# =============================================================================
# 4. MS-LOAN-SERVICE
# Competencias: DDD (Aggregate Root, Value Objects), Clean Architecture, GoF patterns
# Entry point: webflux + rsocket  |  Driven adapters: r2dbc, asynceventbus(kafka)
# =============================================================================
scaffold_service "ms-loan-service" "Loan"
cd "$BASE_DIR/ms-loan-service"
./gradlew gep --type=webflux --authorization=true -q
./gradlew gep --type=rsocket -q
./gradlew gda --type=r2dbc -q
./gradlew gda --type=asynceventbus --eda=true --tech=kafka -q
./gradlew gda --type=redis --mode=repository -q
./gradlew gm --name=Loan -q
./gradlew gm --name=LoanAmount -q
./gradlew gm --name=InterestRate -q
./gradlew gm --name=CreditScore -q
./gradlew guc --name=RequestLoan -q
./gradlew guc --name=ApproveLoan -q
./gradlew guc --name=CalculateInstallments -q
./gradlew gat -q
echo "    [OK] ms-loan-service: webflux + rsocket + r2dbc + kafka + DDD models + BDD"

# =============================================================================
# 5. MS-FRAUD-SERVICE
# Competencias: EDA (Kafka), protocolos no convencionales (RSocket), LIFO/FIFO queues
# Entry point: kafka + rsocket  |  Driven adapters: mongodb, asynceventbus(kafka+rabbitmq)
# =============================================================================
scaffold_service "ms-fraud-service" "Fraud"
cd "$BASE_DIR/ms-fraud-service"
./gradlew gep --type=kafka -q
./gradlew gep --type=rsocket -q
./gradlew gda --type=mongodb -q
./gradlew gda --type=asynceventbus --eda=true --tech=kafka,rabbitmq -q
./gradlew gda --type=redis --mode=template -q
./gradlew gm --name=FraudAlert -q
./gradlew gm --name=TransactionPattern -q
./gradlew guc --name=AnalyzeTransaction -q
./gradlew guc --name=ManagePriorityQueue -q
echo "    [OK] ms-fraud-service: kafka + rsocket + mongodb + eda(kafka+rabbitmq) + LIFO/FIFO"

# =============================================================================
# 6. MS-NOTIFICATION-SERVICE
# Competencias: Protocolos (WebSocket STOMP), EDA (RabbitMQ), AMQP
# Entry point: asynceventhandler(rabbitmq) + generic(websocket-stomp)
# Driven adapters: asynceventbus(rabbitmq)
# =============================================================================
scaffold_service "ms-notification-service" "Notification"
cd "$BASE_DIR/ms-notification-service"
./gradlew gep --type=asynceventhandler --eda=true --tech=rabbitmq -q
./gradlew gep --type=generic --name=WebSocketStomp -q
./gradlew gda --type=asynceventbus --eda=true --tech=rabbitmq -q
./gradlew gda --type=mongodb -q
./gradlew gm --name=Notification -q
./gradlew gm --name=NotificationChannel -q
./gradlew guc --name=SendNotification -q
./gradlew guc --name=ManageSubscription -q
echo "    [OK] ms-notification-service: rabbitmq-handler + websocket-stomp + eda + models"

# =============================================================================
# ARCHIVOS RAÍZ DEL PROYECTO
# =============================================================================
cd "$BASE_DIR"
echo ""
echo ">>> Generando archivos raíz del proyecto..."

echo "    [OK] Todos los microservicios generados exitosamente"
echo ""
echo "============================================================"
echo " Próximos pasos:"
echo "   1. cd <servicio> && ./gradlew build"
echo "   2. docker-compose up -d (infraestructura)"
echo "   3. Implementar dominio en cada ms"
echo "============================================================"
