# Banking Core Platform — Guía Técnica del Assessment

Referencia para sustentar cada competencia evaluada, con código real del proyecto.

---

## 1. Protocolos no convencionales

### WebSocket + STOMP — `ms-notification-service`

**Características del protocolo:**

| Aspecto | WebSocket | STOMP |
|---|---|---|
| Capa | TCP bidireccional | Protocolo de mensajería SOBRE WebSocket |
| Dirección | Full-duplex | Publish/Subscribe con topics |
| Overhead | Sin HTTP headers en cada mensaje | Frame con comando + headers + body |
| Casos de uso | Canal de comunicación | Topics, subscripciones, heartbeat |

**Estructura de frames STOMP:**
```
CONNECT                          # Cliente → Servidor al conectarse
accept-version:1.2
Authorization:Bearer eyJhbG...
^@

SUBSCRIBE                        # Cliente se suscribe a un topic
id:sub-0
destination:/topic/notifications/user123
^@

MESSAGE                          # Servidor → Cliente (notificación bancaria)
destination:/topic/notifications/user123
content-type:application/json

{"title":"Transferencia recibida","body":"$500,000 acreditados","type":"CREDIT"}
^@

DISCONNECT                       # Cierre de sesión
receipt:77
^@
```

**Flujo en el proyecto:**
```
RabbitMQ → NotificationRabbitConfig → SendNotificationUseCase
         → NotificationController.sendToUser()
         → SimpMessagingTemplate → WebSocket STOMP → cliente web/móvil
```

---

### SOAP (WS-SOAP) — `ms-transaction-service`

**Dos roles: servidor + cliente**

```
Servidor SOAP: recibe llamadas de bancos corresponsales legacy (ACH)
Cliente SOAP:  llama al banco externo para confirmar transferencias interbancarias
WSDL:          GET http://localhost:8082/ws/banking.wsdl
```

**Estructura mensaje SOAP:**
```xml
<soapenv:Envelope>
  <soapenv:Header>
    <wsse:Security><!-- WS-Security: autenticación --></wsse:Security>
  </soapenv:Header>
  <soapenv:Body>
    <tx:InterBankTransferRequest>
      <tx:sourceAccount>ACC-001</tx:sourceAccount>
      <tx:amount>500000.00</tx:amount>
    </tx:InterBankTransferRequest>
  </soapenv:Body>
</soapenv:Envelope>
```

---

### RSocket — `ms-fraud-service`

**4 modelos de comunicación:**

| Modelo | Descripción | Uso en fraude |
|---|---|---|
| Request-Response | 1 → 1 | Consultar alerta por ID |
| Fire-and-Forget | 1 → 0 | Reportar falso positivo (sin esperar) |
| Request-Stream | 1 → N | **Stream de alertas críticas en tiempo real** |
| Channel | N → N | Análisis bidireccional (ML pipeline) |

---

### Colas LIFO y FIFO — `FraudDetectionUseCase`

```java
// FIFO (Queue) — revisión NORMAL: orden de llegada, justo
private final Queue<FraudAlert> normalQueue = new LinkedList<>();
normalQueue.offer(alert);  // agrega al FINAL
normalQueue.poll();        // saca del FRENTE — primero en entrar, primero en salir

// LIFO (Stack) — fraude CRÍTICO: tarjeta clonada activa
// La alerta más RECIENTE es más urgente → puede detener el daño en curso
private final Deque<FraudAlert> criticalStack = new ArrayDeque<>();
criticalStack.push(alert); // agrega al TOPE
criticalStack.pop();       // saca del TOPE — último en entrar, primero en salir

// Dequeue con prioridad: críticos primero
public FraudAlert dequeueNext() {
    if (!criticalStack.isEmpty()) return criticalStack.pop();  // LIFO
    return normalQueue.poll();                                  // FIFO
}
```

---

## 2. SQL — Transacciones y TCL

### TCL completo + ACID — `V1__init_schema.sql` + `ExecuteTransferUseCase`

**TCL (Transaction Control Language):**
```sql
BEGIN;                                    -- Inicia transacción
  UPDATE accounts SET balance = balance - 500000 WHERE id = 'ACC-001';
  SAVEPOINT after_debit;                  -- Punto de recuperación parcial

  UPDATE accounts SET balance = balance + 500000 WHERE id = 'ACC-002';
  -- Si este falla:  ROLLBACK TO SAVEPOINT after_debit  (solo revierte el crédito)
  -- Si todo OK:     COMMIT                             (confirma todo)
COMMIT;
```

**ACID en el proyecto:**

| Propiedad | Implementación |
|---|---|
| **Atomicidad** | `@Transactional` — débito + crédito como unidad indivisible |
| **Consistencia** | `CHECK (balance >= 0)`, `CHECK (amount > 0)` en DDL |
| **Aislamiento** | `FOR UPDATE` en stored procedure — lock pesimista sobre la fila |
| **Durabilidad** | `COMMIT` escribe en WAL de PostgreSQL antes de responder |

**Stored Procedure con SAVEPOINT:**
```sql
CREATE OR REPLACE PROCEDURE sp_execute_transfer(p_tx_id VARCHAR, p_source VARCHAR,
                                                 p_target VARCHAR, p_amount NUMERIC)
LANGUAGE plpgsql AS $$
BEGIN
    SELECT balance INTO v_balance FROM accounts WHERE id = p_source FOR UPDATE;

    IF v_balance < p_amount THEN
        UPDATE transactions SET status = 'FAILED' WHERE id = p_tx_id;
        RETURN;
    END IF;

    UPDATE accounts SET balance = balance - p_amount WHERE id = p_source;
    SAVEPOINT after_debit;

    BEGIN
        UPDATE accounts SET balance = balance + p_amount WHERE id = p_target;
        UPDATE transactions SET status = 'COMPLETED' WHERE id = p_tx_id;
    EXCEPTION WHEN OTHERS THEN
        ROLLBACK TO SAVEPOINT after_debit;   -- Solo revierte el crédito
        UPDATE transactions SET status = 'FAILED' WHERE id = p_tx_id;
    END;
END;
$$;
```

**Índices implementados:**
```sql
CREATE INDEX idx_tx_source ON transactions(source_account_id);       -- B-Tree estándar
CREATE INDEX idx_tx_pending ON transactions(created_at DESC)
    WHERE status = 'PENDING';                                          -- Parcial: menos espacio
CREATE INDEX idx_tx_account_date
    ON transactions(source_account_id, created_at DESC);              -- Compuesto: reporting
CREATE INDEX idx_audit_new_data
    ON transaction_audit_log USING gin(new_data);                     -- GIN sobre JSONB
```

**Trigger de auditoría con JSONB:**
```sql
-- JSONB: almacenamiento binario, más eficiente para queries sobre JSON
CREATE FUNCTION fn_audit_transaction() RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.status <> NEW.status THEN
        INSERT INTO transaction_audit_log(transaction_id, operation, old_data, new_data)
        VALUES (NEW.id, 'UPDATE', row_to_json(OLD)::jsonb, row_to_json(NEW)::jsonb);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_transaction
    AFTER INSERT OR UPDATE OR DELETE ON transactions
    FOR EACH ROW EXECUTE FUNCTION fn_audit_transaction();
```

---

## 3. Concurrencia y Paralelismo

### Diferencia conceptual

```
PROCESO: Unidad aislada con memoria propia → cada microservicio es un proceso Docker

HILO: Unidad dentro del proceso, comparte memoria
  Platform Thread: ~2MB stack, máximo ~1000 por JVM
  Virtual Thread (Java 21): ~1KB stack, millones por JVM

CONCURRENCIA: Múltiples tareas EN PROGRESO (pueden no ejecutarse al mismo tiempo)
  → Un core alternando entre tareas (interleaving)

PARALELISMO: Múltiples tareas ejecutándose AL MISMO TIEMPO
  → Requiere múltiples cores físicos
```

### ExecutorService, Runnable, Callable — `CalculateInstallmentsUseCase`

```java
// Virtual Threads (Java 21): ligeros, ideales para I/O
ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

// RUNNABLE: tarea SIN retorno — solo side effects
executor.submit((Runnable) () ->
    log.info("Auditoría async: loanId={}", loanId)
);

// CALLABLE<T>: tarea CON retorno — necesitas el resultado
Future<LoanScenario> future = executor.submit((Callable<LoanScenario>) () -> {
    InterestRate rate = calculateRate(termMonths);
    return new LoanScenario(termMonths, rate, installment); // retorna T
});
LoanScenario result = future.get(5, TimeUnit.SECONDS); // bloquea hasta tener resultado

// invokeAll: lanza TODOS en PARALELO, espera que terminen todos
List<Future<LoanScenario>> futures = executor.invokeAll(tasks);

// CompletableFuture: composición async moderna
CompletableFuture<BigDecimal> totalInterest = CompletableFuture
    .supplyAsync(() -> rate.calculateMonthlyInstallment(principal, term))
    .thenApply(monthly -> monthly.multiply(BigDecimal.valueOf(term)).subtract(principal))
    .exceptionally(e -> BigDecimal.ZERO);
```

### Schedulers reactivos

```java
Schedulers.boundedElastic() // I/O: BD, Redis, HTTP, SOAP — pool variable (max 10*cores)
Schedulers.parallel()       // CPU-bound: cálculos — pool fijo = núcleos
Schedulers.single()         // Tareas secuenciales — 1 solo thread

// publishOn vs subscribeOn
mono.subscribeOn(Schedulers.boundedElastic()) // dónde se SUSCRIBE (donde empieza)
    .publishOn(Schedulers.parallel())         // dónde CONTINÚA después de este punto
```

---

## 4. NoSQL — CAP y BASE

### Teorema CAP — las 3 propiedades

```
C — Consistencia:    todos los nodos ven los mismos datos al mismo tiempo
A — Disponibilidad:  siempre se responde (aunque no sea el dato más reciente)
P — Tolerancia:      funciona aunque haya partición de red entre nodos

REGLA CLAVE: En presencia de partición, debes elegir C o A (no los dos).
```

### Combinaciones y cuándo elegir

| Combinación | BDs ejemplo | Cuándo elegir | Caso en este proyecto |
|---|---|---|---|
| **CP** | PostgreSQL, MongoDB majority | Datos financieros — NUNCA mostrar saldo incorrecto | `ms-account`, `ms-transaction` |
| **AP** | Cassandra, DynamoDB, MongoDB eventual | Alertas, notificaciones — mejor entregar aunque sea eventual | `ms-fraud`, `ms-notification` |
| **CA** | PostgreSQL single-node | Sin riesgo de partición (un solo nodo) — raro en producción | Tests locales |

**Ejemplos bancarios reales:**
```
CP — "¿Cuánto saldo tengo?"
  Mejor rechazar el request que dar dato incorrecto.
  Si hay partición → el nodo que no tiene quorum RECHAZA la lectura.
  BD: PostgreSQL en ms-account-service

AP — "¿Hay alertas de fraude nuevas?"
  Mejor responder con datos de hace 2s que no responder nada.
  Si hay partición → el nodo da lo que tiene (puede estar desactualizado).
  BD: MongoDB en ms-fraud-service
```

### BASE vs ACID

```
ACID (PostgreSQL — transacciones):
  Atomicity  : débito + crédito como una sola unidad
  Consistency: saldo nunca negativo (CHECK constraint)
  Isolation  : dos transferencias simultáneas no se interfieren (FOR UPDATE)
  Durability : commit en disco antes de responder

BASE (MongoDB — fraude, notificaciones):
  Basically Available  : siempre responde
  Soft State           : el estado puede cambiar sin input externo
  Eventually Consistent: todos los nodos convergen... eventualmente
```

---

## 5. Caché — Estrategias Redis

### Las 4 estrategias — `CacheStrategyUseCase`

```java
// ─── CACHE-ASIDE (Lazy Loading) ─────────────────────────────────────────────
// Lee: Redis → miss → PostgreSQL → guarda en Redis
// Cuándo: la célula probablemente usa esta — es la más común
public Mono<Account> findByIdCacheAside(String id) {
    return redis.findById(id)
        .switchIfEmpty(
            db.findById(id)
              .flatMap(a -> redis.save(a, TTL).thenReturn(a))
        );
}

// ─── WRITE-THROUGH ───────────────────────────────────────────────────────────
// Escribe SIEMPRE en PostgreSQL Y Redis — garantiza consistencia
// Cuándo: datos muy leídos que deben ser siempre frescos
public Mono<Account> updateWriteThrough(Account account) {
    return db.save(account)
        .flatMap(saved -> redis.save(saved, TTL).thenReturn(saved));
}

// ─── READ-THROUGH ────────────────────────────────────────────────────────────
// La caché llama a BD internamente — app nunca habla con BD directamente
// Cuándo: simplicidad total en la app
public Mono<Account> findByIdReadThrough(String id) {
    return redis.findOrLoad(id, () -> db.findById(id), TTL);
}

// ─── WRITE-BEHIND (Write-Back) ───────────────────────────────────────────────
// Escribe en Redis → responde → persiste en BD async
// Cuándo: alta velocidad escritura, eventual consistency OK
// NO usar para saldos bancarios — solo contadores, estadísticas
public Mono<Void> incrementFailedAttemptWriteBehind(String id) {
    return redis.incrementCounter("failed_attempts:" + id)
        .doOnSuccess(count -> {
            if (count >= 3) persistAsync(id, count); // BD async, sin bloquear
        }).then();
}
```

**Cómo identificar qué estrategia usa tu célula:**
```
¿El código busca en caché, luego en BD, luego guarda en caché? → Cache-Aside
¿El código siempre escribe en BD Y caché al mismo tiempo? → Write-Through
¿El código nunca llama directamente a BD? → Read-Through
¿El código escribe en caché y la BD se actualiza después? → Write-Behind
```

---

## 6. Pruebas BDD

### Cucumber — `ms-loan-service`

**Generar scaffold con el plugin de Bancolombia:**
```bash
./gradlew gat   # generateAcceptanceTest
./gradlew test  # ejecutar
# Reporte: build/reports/cucumber/index.html
```

**Estructura del feature file:**
```gherkin
Feature: Gestión de préstamos bancarios

  Background:
    Given el servicio de préstamos está activo

  Scenario: Solicitud exitosa con buen score
    Given el cliente "CUST-001" no tiene préstamos activos
    When el cliente solicita un préstamo de 10000000 COP a 36 meses
    Then el préstamo debe ser creado con estado "PENDING"
    And la respuesta debe tener código HTTP 201

  Scenario Outline: Cálculo de cuotas parametrizado
    When se calcula cuota de <monto> a <plazo> meses con tasa <tasa>%
    Then la cuota mensual debe ser aproximadamente <cuota_esperada> COP

    Examples:
      | monto    | plazo | tasa | cuota_esperada |
      | 10000000 | 12    | 1.2  | 896000         |
      | 10000000 | 36    | 1.5  | 347000         |
```

**ArchUnit — valida la arquitectura en tiempo de test:**
```java
@ArchTest
static final ArchRule domain_no_depends_on_infrastructure =
    noClasses().that().resideInAPackage("..model..")
        .should().dependOnClassesThat()
        .resideInAnyPackage("..r2dbc..", "..kafka..", "..redis..");
```

---

## 7. Paradigma Reactivo

### Los 4 pilares del Reactive Manifesto

```
RESPONSIVE  — ms-api-gateway responde en <100ms incluso con servicios caídos (fallback CB)
RESILIENT   — Circuit Breaker previene fallos en cascada; onErrorResume para Redis
ELASTIC     — Kafka consumer groups escalan con pods; ECS Fargate auto-scaling
MESSAGE-DRIVEN — Kafka/RabbitMQ: comunicación async entre microservicios (no REST síncrono)
```

### Operadores clave

```java
Mono<T>   // 0 o 1 elemento asíncrono
Flux<T>   // 0 a N elementos asíncronos

.map(x -> transform(x))           // transformación SÍNCRONA
.flatMap(x -> asyncOp(x))         // transformación ASÍNCRONA — retorna Publisher
.switchIfEmpty(Mono.error(...))    // fallback si vacío
.onErrorResume(e -> fallback())    // recuperación de error
.doOnSuccess(x -> log(x))         // side effect (sin cambiar el valor)
.zip(mono1, mono2)                 // ejecutar en PARALELO, combinar resultados
.subscribeOn(Schedulers.boundedElastic())  // pool de threads para I/O
```

### Backpressure

```java
// El CONSUMIDOR controla la velocidad del PRODUCTOR
Flux.range(1, 1_000_000)
    .onBackpressureBuffer(1000)    // buffer si consumer es lento
    .subscribe(item -> processSlowly(item));

// Kafka aplica backpressure naturalmente: consumer PULL
// No recibe más mensajes hasta que pida más (a diferencia de RabbitMQ que hace PUSH)
```

---

## 8. Patrones GoF

### Creacionales

```java
// FACTORY METHOD: encapsula creación con invariantes
public static Loan create(String customerId, LoanAmount amount, ...) {
    validateCreation(customerId, amount, termMonths);  // valida ANTES de crear
    return Loan.builder().status(LoanStatus.PENDING).build(); // siempre PENDING
}

// BUILDER (Lombok toBuilder): copia inmutable con cambios
public Loan approve(InterestRate rate) {
    status.validateTransition(LoanStatus.APPROVED);
    return this.toBuilder()
        .status(LoanStatus.APPROVED)
        .interestRate(rate)
        .updatedAt(LocalDateTime.now())
        .build(); // nuevo objeto, el original no cambia
}
```

### Estructurales

```java
// ADAPTER: traduce entre el contrato del dominio y la tecnología
public class LoanRepositoryAdapter implements LoanRepository { // Target: port
    private final R2dbcLoanJpaRepository jpaRepository;        // Adaptee: R2DBC

    @Override
    public Mono<Loan> save(Loan loan) {
        return jpaRepository.save(mapper.toEntity(loan)) // Loan → Entity
                .map(mapper::toDomain);                  // Entity → Loan
    }
}

// PROXY: Spring AOP genera proxy en runtime para @Transactional
// El proxy intercepta la llamada, abre la transacción, invoca el método, hace commit/rollback

// DECORATOR: Resilience4j decora las rutas sin cambiar la lógica de routing
```

### Comportamentales

```java
// STRATEGY: política inyectada — el UseCase no la conoce
public class RequestLoanUseCase {
    private final CreditPolicy creditPolicy; // estrategia inyectada por Spring

    public Mono<Loan> evaluateLoan(String id) {
        return loanRepository.findById(id)
            .flatMap(loan -> creditPolicy.evaluate(loan)); // delega en la estrategia
    }
}
// StandardCreditPolicy, PremiumCreditPolicy, MicroLoanCreditPolicy → intercambiables

// STATE: enum con lógica de transición
public enum LoanStatus {
    PENDING  { boolean canTransitionTo(LoanStatus n) { return n==APPROVED||n==REJECTED; } },
    APPROVED { boolean canTransitionTo(LoanStatus n) { return n==DISBURSED||n==CANCELLED; } },
    DISBURSED{ boolean canTransitionTo(LoanStatus n) { return false; } };
}

// OBSERVER: publica eventos sin conocer los consumidores
eventPublisher.publishLoanApproved(loan); // ms-notification y ms-fraud se suscriben en Kafka
```

---

## 9. Patrones de Tolerancia a Fallos

```yaml
# CIRCUIT BREAKER — 3 estados
# CLOSED → OPEN (>50% fallos en 10 peticiones) → HALF-OPEN → CLOSED
resilience4j.circuitbreaker.instances.account-service:
  slidingWindowSize: 10
  failureRateThreshold: 50     # OPEN si >50% fallan
  waitDurationInOpenState: 10s # Espera 10s antes de HALF-OPEN

# RETRY — reintentos con backoff exponencial
resilience4j.retry.instances.account-service:
  maxAttempts: 3
  waitDuration: 500ms
  enableExponentialBackoff: true  # 500ms → 1000ms → 2000ms

# RATE LIMITING — protege contra brute force y sobrecarga
redis-rate-limiter.replenishRate: 100      # 100 req/s por usuario
redis-rate-limiter.burstCapacity: 150

# BULKHEAD — limita concurrencia para aislar fallos
resilience4j.bulkhead.instances.transaction-service:
  maxConcurrentCalls: 20       # máximo 20 llamadas simultáneas
  maxWaitDuration: 100ms       # espera máximo 100ms si está lleno

# FALLBACK — respuesta cuando el circuito está abierto
# → FallbackController devuelve 503 con mensaje informativo
```

---

## 10. Clean Architecture

### Regla de dependencia — siempre hacia adentro

```
infrastructure  →  domain
                   (NUNCA domain → infrastructure)

domain/model:    Entidades, Value Objects, Ports (interfaces)
domain/usecase:  Lógica de negocio pura (solo conoce interfaces del model)
infrastructure:
  entry-points:  Driving adapters (REST, SOAP, Kafka, RSocket, WebSocket)
  driven-adapters: Driven adapters (R2DBC, Kafka, Redis, MongoDB)
```

**Validado con ArchUnit:**
```java
@ArchTest
static ArchRule domain_never_depends_on_infra =
    noClasses().that().resideInAPackage("..model..")
        .should().dependOnClassesThat()
        .resideInAnyPackage("..r2dbc..", "..kafka..", "..redis..");
```

---

## 11. EDA — Event-Driven Architecture

### Topics Kafka y flujo de eventos

```
ms-transaction  → transaction.completed → ms-fraud (análisis)
ms-loan         → loan.requested        → ms-fraud (riesgo crédito)
ms-loan         → loan.approved         → ms-notification (alerta cliente)
ms-fraud        → fraud.critical.alert  → ms-notification (alerta urgente)
```

### Conceptos implementados

```java
@KafkaListener(
    topics      = "transaction.completed",
    groupId     = "fraud-detection-group",  // escala horizontal — 1 grupo, N pods
    concurrency = "3"                        // 1 thread por partición
)
public void onTransactionCompleted(@Payload dto, Acknowledgment ack) {
    // At-least-once: ACK solo si el procesamiento fue exitoso
    // Si falla sin ACK → Kafka reentrega el mensaje
    fraudDetectionUseCase.analyzeTransaction(toEvent(dto))
        .doOnSuccess(alert -> ack.acknowledge())
        .subscribe();
}
```

### Kafka vs RabbitMQ

| | Kafka | RabbitMQ |
|---|---|---|
| Retención | Días/semanas — persiste aunque se consuma | Solo hasta que se consume |
| Modelo | Consumer PULL — jala a su ritmo (backpressure) | PUSH — servidor empuja |
| Orden | FIFO por partición | FIFO por cola |
| Redelivery | Rewind del offset | Dead Letter Queue |
| Uso aquí | Eventos de dominio | Notificaciones punto-a-punto |

---

## 12. DevSecOps e IaC

### Pipeline — 6 etapas

```
test     → ./gradlew test + JaCoCo coverage
sonar    → SonarQube análisis de calidad (solo main/develop)
build    → ./gradlew bootJar → fat JAR
docker   → Multi-stage build → push a GHCR
security → Trivy escanea imagen → bloquea si CRITICAL/HIGH → SARIF al dashboard
deploy   → kubectl rolling update (staging auto, producción manual)
```

### Terraform — AWS

```hcl
# ECS Fargate: sin gestionar EC2
resource "aws_ecs_service" "services" { launch_type = "FARGATE" }

# RDS cifrado + protección borrado en producción
resource "aws_db_instance" "postgres" {
    storage_encrypted   = true
    deletion_protection = var.environment == "prod"
}

# Secretos NUNCA en código — AWS Secrets Manager
resource "aws_secretsmanager_secret" "jwt_secret" { name = "banking/jwt-secret" }
# En el contenedor: valueFrom = ARN del secreto → se inyecta como env var al arrancar
```

---

## 13. DDD — Domain-Driven Design

```java
// AGGREGATE ROOT: punto de entrada único al agregado
public class Loan {                         // Aggregate Root
    private final LoanAmount amount;        // Value Object
    private final InterestRate interestRate;// Value Object
    private final LoanStatus status;        // parte del agregado

    // Nadie puede hacer loan.status = APPROVED directamente
    public Loan approve(InterestRate rate) { ... } // solo a través del AR
}

// VALUE OBJECT: inmutable, sin identidad, comparado por valor
public final class LoanAmount {
    private final BigDecimal value;
    @Override public boolean equals(Object o) {
        return value.compareTo(that.value) == 0; // por valor, no por referencia
    }
}

// PORT (contrato del dominio → implementado por infrastructure)
public interface LoanRepository { Mono<Loan> save(Loan loan); }
public interface CreditPolicy   { Mono<InterestRate> evaluate(Loan loan); }

// BOUNDED CONTEXTS:
// ms-loan:         crédito (Loan, LoanAmount, CreditPolicy)
// ms-account:      cuentas (Account, Balance)
// ms-fraud:        riesgo (FraudAlert, Pattern)
// ms-notification: comunicaciones (Notification, Channel)
```

---

## 14. Seguridad OWASP

| # | Riesgo | Implementación | CWE |
|---|---|---|---|
| A01 | Broken Access Control | JWT en gateway + `@PreAuthorize` + header `X-User-Id` propagado | CWE-285 |
| A02 | Cryptographic Failures | BCrypt cost=12 + JWT HS256 + TLS en ALB + `storage_encrypted=true` | CWE-326 |
| A03 | Injection | R2DBC queries parametrizadas + `@Valid` + JPQL con parámetros | CWE-89 |
| A05 | Security Misconfiguration | Actuator solo expone `/health,/info,/metrics` + usuario no-root en Docker | CWE-16 |
| A06 | Vulnerable Components | Trivy en CI bloquea CRITICAL/HIGH + imágenes base actualizadas | CWE-1035 |
| A07 | Authentication Failures | Rate limit 100 req/s + JWT expira 24h + BCrypt lento (~300ms hash) | CWE-307 |
