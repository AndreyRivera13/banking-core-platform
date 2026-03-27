# Documentación de Arquitectura — Banking Core Platform

## 1. Visión General

Sistema bancario en microservicios construido con el **scaffold de Bancolombia**
(`co.com.bancolombia.cleanArchitecture`), Java 21, Spring Boot 3.2.5 y Spring WebFlux.

Cada decisión técnica mapea a una competencia del assessment de seniority.

---

## 2. Clean Architecture — Estructura por microservicio

```
ms-XXX-service/
├── domain/
│   ├── model/              ← Entidades, Value Objects, puertos (interfaces)
│   │   └── gateways/       ← Interfaces que el dominio necesita (ports de salida)
│   └── usecase/            ← Lógica de negocio pura — sin dependencias de infra
├── infrastructure/
│   ├── entry-points/       ← Driving adapters: cómo el mundo llama al sistema
│   │   ├── reactive-web/   ← REST con WebFlux
│   │   ├── soap-endpoint/  ← WS-SOAP para sistemas legacy
│   │   ├── rsocket/        ← RSocket para streaming reactivo
│   │   ├── kafka-consumer/ ← Consumidor de eventos Kafka
│   │   ├── rabbitmq-listener/ ← Consumidor de mensajes RabbitMQ
│   │   └── websocket-stomp/ ← WebSocket con protocolo STOMP
│   └── driven-adapters/    ← Driven adapters: cómo el sistema llama al exterior
│       ├── r2dbc-postgresql/ ← BD reactiva PostgreSQL
│       ├── jpa-repository/  ← BD bloqueante PostgreSQL (ms-transaction)
│       ├── mongodb-adapter/ ← BD documental MongoDB
│       ├── redis-adapter/   ← Caché Redis
│       ├── kafka-publisher/ ← Productor de eventos Kafka
│       └── soap-client/     ← Cliente SOAP para bancos legacy
└── applications/
    └── app-service/        ← Punto de entrada (main), configuración, DI
```

**Regla de dependencia**: las flechas apuntan siempre hacia el dominio.
`infrastructure` depende de `domain`. `domain` no conoce Spring, PostgreSQL ni Kafka.

---

## 3. Microservicios y competencias del assessment

### ms-api-gateway (puerto 8080)

**Propósito**: Punto de entrada único. Autenticación, enrutamiento y resiliencia.

**Competencias demostradas**:
- Patrones de tolerancia a fallos: CircuitBreaker, Retry, RateLimit, Bulkhead, Fallback
- Seguridad OWASP: JWT (A01), Rate limiting (A07), TLS (A02)

**Patrones GoF aplicados**:
- Chain of Responsibility: filtros JWT → RateLimit → Route
- Proxy: gateway intercepta toda petición antes de los servicios
- Decorator: Resilience4j decora las rutas sin modificar la lógica de enrutamiento

**Circuit Breaker — estados**:
```
CLOSED ──(fallos > 50%)──► OPEN ──(10s)──► HALF-OPEN
  ▲                                              │
  └──────────(peticiones OK)────────────────────┘
```

---

### ms-account-service (puerto 8081)

**Propósito**: Gestión de cuentas bancarias con paradigma reactivo completo.

**Competencias demostradas**:
- Paradigma reactivo (Reactive Manifesto: Responsive, Resilient, Elastic, Message-driven)
- Las 4 estrategias de caché Redis
- CAP Theorem: PostgreSQL elegido por Consistencia (CP) sobre Disponibilidad

**Paradigma Reactivo — operadores principales**:

| Operador | Uso |
|---|---|
| `map()` | Transformación síncrona (no retorna Publisher) |
| `flatMap()` | Transformación asíncrona (retorna `Mono`/`Flux`) |
| `switchIfEmpty()` | Fallback si el Publisher está vacío |
| `onErrorResume()` | Recuperación ante error |
| `zip()` | Combinar múltiples Publishers en paralelo |
| `subscribeOn()` | En qué thread pool se ejecuta la suscripción |
| `publishOn()` | Cambiar thread pool a partir de ese punto |

**Schedulers**:
```
boundedElastic() → I/O: base de datos, HTTP, caché (máx. 10×núcleos)
parallel()       → CPU: cálculos intensivos (= núcleos del procesador)
single()         → 1 thread: operaciones que deben ser secuenciales
immediate()      → Thread actual: sin cambio de contexto
```

**4 Estrategias de Caché — comparativa**:

| Estrategia | Flujo | Ventaja | Riesgo | Uso en el banco |
|---|---|---|---|---|
| Cache-Aside | App → Caché → Miss → BD → Caché | Simple | Caché frío al inicio | Saldos poco consultados |
| Read-Through | App → Caché → Caché llama BD | App más simple | Latencia en miss | Perfil del cliente |
| Write-Through | Escribe BD + Caché | Consistencia total | Latencia en escritura | Saldos cuentas premium |
| Write-Behind | Escribe Caché → BD async | Máxima performance | Pérdida si cae Redis | Contadores de intentos |

**CAP Theorem — decisiones de diseño**:

El teorema CAP afirma que un sistema distribuido solo puede garantizar 2 de 3:
- **C**onsistency: todos los nodos ven los mismos datos al mismo tiempo
- **A**vailability: siempre se recibe una respuesta (puede ser desactualizada)
- **P**artition tolerance: el sistema funciona aunque haya fallo de red entre nodos

| Servicio | BD elegida | Combinación CAP | Justificación bancaria |
|---|---|---|---|
| ms-account | PostgreSQL | CP | Un saldo DEBE ser consistente. No puedo tener $0 en un nodo y $1M en otro |
| ms-transaction | PostgreSQL | CP | ACID crítico: dos débitos simultáneos podrían llevar saldo negativo |
| ms-loan | PostgreSQL | CP | El estado del préstamo debe ser único y consistente |
| ms-fraud | MongoDB | AP | Prefiero disponibilidad: mejor detectar fraude con dato levemente desactualizado que no detectar nada |
| ms-notification | MongoDB | AP | Una notificación entregada dos veces es tolerable; no entregarla no lo es |

**BASE vs ACID**:
- MongoDB sigue BASE: **B**asically Available, **S**oft state, **E**ventually consistent
- PostgreSQL sigue ACID: **A**tomicity, **C**onsistency, **I**solation, **D**urability

---

### ms-transaction-service (puerto 8082)

**Propósito**: Transferencias bancarias con control total de transacciones SQL.

**Competencias demostradas**:
- SQL TCL (Transaction Control Language)
- Stored procedures, índices, vistas, triggers, PL/pgSQL
- SOAP como servidor y como cliente
- Concurrencia: ExecutorService, Callable, Runnable

**TCL — Control de Transacciones**:

```sql
-- BEGIN: inicia la transacción
BEGIN;

  -- DML: operaciones de datos
  UPDATE accounts SET balance = balance - 500000 WHERE id = 'ACC-001';

  -- SAVEPOINT: punto de recuperación parcial
  SAVEPOINT after_debit;

  -- Si falla el acreditamiento:
  -- ROLLBACK TO SAVEPOINT after_debit;  ← solo revierte desde el SAVEPOINT
  -- No se pierde el débito (útil para registro de intentos fallidos)

  UPDATE accounts SET balance = balance + 500000 WHERE id = 'ACC-002';

-- COMMIT: confirma todos los cambios en disco (Durabilidad de ACID)
COMMIT;
```

**Índices — tipos implementados**:

```sql
-- B-Tree (default): búsquedas por igualdad y rango
CREATE INDEX idx_tx_source_account ON transactions(source_account_id);

-- Índice parcial: solo indexa filas que cumplen la condición
-- Ocupa menos espacio y es más rápido que un índice completo
CREATE INDEX idx_tx_pending ON transactions(created_at DESC)
WHERE status = 'PENDING';

-- Índice compuesto: múltiples columnas para queries específicas
CREATE INDEX idx_tx_account_date ON transactions(source_account_id, created_at DESC);

-- Índice GIN sobre JSONB: permite queries dentro del JSON binario
CREATE INDEX idx_audit_new_data ON transaction_audit_log USING gin(new_data);
```

**SOAP — Protocolo WS-SOAP**:

Estructura de un mensaje SOAP:
```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/">
  <soapenv:Header>
    <!-- WS-Security: autenticación entre sistemas -->
    <wsse:Security>
      <wsse:UsernameToken>
        <wsse:Username>banking-client</wsse:Username>
        <wsse:Password>secret</wsse:Password>
      </wsse:UsernameToken>
    </wsse:Security>
  </soapenv:Header>
  <soapenv:Body>
    <tns:CheckBalanceRequest xmlns:tns="http://banking.co.com/ws/transactions">
      <tns:accountId>ACC-001</tns:accountId>
    </tns:CheckBalanceRequest>
  </soapenv:Body>
</soapenv:Envelope>
```

**ms-transaction-service** actúa como:
- **Servidor SOAP**: expone `CheckBalance` e `InterBankTransfer` para bancos legacy
- **Cliente SOAP**: llama al banco ACH externo via `LegacyBankSoapClient`

**Concurrencia — interfaces Java**:

| Interfaz | Retorna | Puede lanzar excepción | Cuándo usar |
|---|---|---|---|
| `Runnable` | `void` | No (solo RuntimeException) | Tarea sin resultado: auditoría, logging |
| `Callable<T>` | `T` (Future) | Sí (checked) | Tarea con resultado: cálculo de comisión |
| `CompletableFuture<T>` | `T` (composable) | via exceptionally() | Cadenas asíncronas modernas |
| `Mono<T>` (Reactor) | `T` (reactivo) | via onErrorResume() | En stacks reactivos WebFlux |

```java
ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor(); // Java 21

// Runnable: sin retorno
executor.submit((Runnable) () -> auditLog.write(operation));

// Callable: con retorno
Future<BigDecimal> fee = executor.submit((Callable<BigDecimal>) () ->
    calculateFee(amount, accountType)
);
BigDecimal result = fee.get(5, TimeUnit.SECONDS); // Bloquea hasta obtener resultado

// CompletableFuture: composición sin bloquear
CompletableFuture.supplyAsync(() -> calculateFee(amount, accountType))
    .thenApply(fee -> amount.subtract(fee))
    .thenAccept(net -> log.info("Monto neto: {}", net));
```

---

### ms-loan-service (puerto 8083, RSocket: 7083)

**Propósito**: Créditos bancarios con DDD completo y todos los patrones GoF.

**Competencias demostradas**:
- DDD: Aggregate Root, Value Objects, Domain Services, puertos
- Clean Architecture con validación ArchUnit
- Patrones GoF: 9 patrones explícitos
- BDD con Cucumber (12 escenarios)

**DDD — Aggregate Root**:

`Loan` es el Aggregate Root porque:
1. Es la entidad principal con identidad propia (UUID)
2. Controla el acceso a todas las entidades del agregado
3. Es el único punto de entrada para cambios de estado
4. Garantiza las invariantes de negocio (nadie puede crear un Loan con estado inválido)

```
Aggregate: Loan
├── Loan (Aggregate Root)    → tiene id, controla el ciclo de vida
├── LoanAmount (VO)          → monto con validaciones y operaciones
├── InterestRate (VO)        → tasa con cálculo de amortización
└── CreditScore (VO)         → score con clasificación de riesgo
```

**Value Objects vs Entidades**:

| Característica | Value Object | Entidad |
|---|---|---|
| Identidad | No tiene (se compara por valor) | Tiene id único |
| Mutabilidad | Inmutable | Puede mutar |
| Ejemplo | `LoanAmount(10M COP)` == `LoanAmount(10M COP)` | `Loan(id=X)` ≠ `Loan(id=Y)` aunque mismos datos |
| En el banco | Monto, Tasa, Score | Préstamo, Cliente, Cuenta |

**Patrones GoF implementados**:

| Patrón | Tipo | Dónde | Qué hace |
|---|---|---|---|
| Factory Method | Creacional | `Loan.create()`, `FraudAlert.create()` | Encapsula creación con invariantes |
| Builder | Creacional | `@Builder(toBuilder=true)` en todos los modelos | Construcción fluida + copias inmutables |
| Singleton | Creacional | `@Service`, `@Component` de Spring | Una instancia por ApplicationContext |
| Adapter | Estructural | `LoanRepositoryAdapter`, `KafkaLoanEventPublisher` | Adapta puerto del dominio a tecnología |
| Facade | Estructural | `RequestLoanUseCase` | Oculta complejidad: BD + caché + Kafka + validaciones |
| Proxy | Estructural | `@Transactional` (Spring AOP) | Proxy que envuelve métodos con gestión de transacciones |
| Decorator | Estructural | Resilience4j en gateway | Añade CB/Retry sin modificar la lógica |
| Strategy | Comportamental | `CreditPolicy` (StandardCreditPolicy, PremiumCreditPolicy) | Intercambia política de crédito sin cambiar el UseCase |
| Observer | Comportamental | `LoanEventPublisher` → Kafka | El dominio publica eventos sin conocer consumidores |
| State | Comportamental | `LoanStatus.canTransitionTo()` | Máquina de estados con transiciones válidas |
| Chain of Responsibility | Comportamental | Filtros del gateway JWT→RateLimit→Route | Cada filtro decide si pasa o bloquea |
| Mediator | Comportamental | RabbitMQ Exchange | Media entre productores y consumidores de notificaciones |

---

### ms-fraud-service (puerto 8084, RSocket: 7084)

**Propósito**: Detección de fraude en tiempo real con EDA y RSocket.

**Competencias demostradas**:
- EDA: Kafka consumer con at-least-once, consumer groups, FIFO por partición
- Protocolos no convencionales: RSocket (4 modelos de interacción)
- Colas LIFO y FIFO con justificación de negocio
- NoSQL MongoDB: decisión CAP justificada (AP sobre CP)

**EDA — Event-Driven Architecture**:

```
ms-transaction-service ──(Kafka: transaction.completed)──► ms-fraud-service
ms-loan-service        ──(Kafka: loan.requested)        ──► ms-fraud-service
ms-fraud-service       ──(RabbitMQ: fraud.notification) ──► ms-notification-service
```

Conceptos EDA implementados:
- **At-least-once delivery**: `Acknowledgment.acknowledge()` solo tras procesamiento exitoso
- **Consumer group**: todos los pods de ms-fraud comparten `fraud-detection-group`
- **FIFO por partición**: clave = `transactionId` → misma cuenta → misma partición → orden cronológico
- **Desacoplamiento temporal**: ms-fraud puede caer; Kafka conserva mensajes y los reentrega

**Kafka vs RabbitMQ — cuándo usar cada uno**:

| Criterio | Kafka | RabbitMQ |
|---|---|---|
| Tipo | Event log distribuido | Message broker tradicional |
| Retención | Días / semanas (configurable) | Hasta que se consume |
| Modelo de consumo | Pull (el consumer jala a su ritmo) | Push (el broker empuja al consumer) |
| Orden | FIFO garantizado por partición | FIFO por cola |
| Replay | Sí (rewind de offset) | No (se pierde al consumir) |
| Múltiples consumidores | Sí (consumer groups independientes) | Compiten por los mensajes |
| Uso en el banco | Eventos de dominio permanentes | Notificaciones punto-a-punto efímeras |

**LIFO vs FIFO — justificación de negocio**:

```
Cola FIFO (LinkedList como Queue):
  offer(A) → offer(B) → offer(C)
  poll() = A, poll() = B, poll() = C    ← Orden de llegada
  Uso: revisión normal de transacciones sospechosas (justo)

Pila LIFO (ArrayDeque como Stack):
  push(A) → push(B) → push(C)
  pop() = C, pop() = B, pop() = A       ← Más reciente primero
  Uso: fraude crítico (tarjeta clonada activa → la última transacción
       puede detener el daño en curso → debe procesarse PRIMERO)
```

**RSocket — 4 modelos de interacción**:

| Modelo | Cliente envía | Servidor responde | Uso en fraude |
|---|---|---|---|
| Request-Response | 1 mensaje | 1 mensaje | Consultar alerta por ID |
| Fire-and-Forget | 1 mensaje | Nada | Reportar falso positivo |
| Request-Stream | 1 mensaje | N mensajes (stream) | Suscribirse a alertas críticas en tiempo real |
| Channel | N mensajes | N mensajes | Análisis bidireccional de patrones |

Ventajas de RSocket sobre REST para comunicación interna:
- **Binario** (Protocol Buffers): más eficiente que JSON
- **Backpressure nativo**: el cliente controla cuántos mensajes recibe
- **Multiplexing**: múltiples streams sobre una sola conexión TCP
- **4 modelos**: REST solo tiene Request-Response

---

### ms-notification-service (puerto 8085)

**Propósito**: Notificaciones en tiempo real con RabbitMQ y WebSocket STOMP.

**Competencias demostradas**:
- Protocolo WebSocket + STOMP
- AMQP con RabbitMQ: Exchange, Queue, Binding, DLQ, TTL
- EDA: desacoplamiento del productor al consumidor

**WebSocket vs HTTP**:

| Aspecto | HTTP | WebSocket |
|---|---|---|
| Conexión | Nueva por cada request | Persistente (TCP bidireccional) |
| Dirección | Solo cliente → servidor | Bidireccional |
| Overhead | Headers grandes en cada request | Solo en el handshake inicial |
| Uso | REST APIs | Notificaciones, chat, dashboards en tiempo real |

**STOMP sobre WebSocket**:

STOMP añade semántica de mensajería a WebSocket (topics, suscripciones, acknowledgments).
Es a WebSocket lo que HTTP es a TCP: un protocolo de aplicación encima del transporte.

Flujo completo de una notificación bancaria:
```
1. ms-transaction completa transferencia
2. Publica en RabbitMQ: exchange "banking.notifications.exchange"
   routing key: "transfer.notification"
3. Exchange enruta a "banking.notifications.queue" (match: "#.notification")
4. ms-notification-service consume de la queue
5. SendNotificationUseCase crea y persiste la Notification
6. NotificationController envía via STOMP a /user/{userId}/queue/notifications
7. Cliente web/móvil recibe el mensaje en tiempo real
```

**Dead Letter Queue (DLQ)**:

Si el procesamiento de una notificación falla repetidamente:
1. RabbitMQ reencola el mensaje (configurable: 3 intentos)
2. Tras agotar reintentos → mueve a `banking.notifications.dlq`
3. El listener de DLQ registra el fallo y alerta al equipo de operaciones
4. Permite revisión manual y reenvío

---

## 4. DevSecOps — Pipeline CI/CD

```
Commit
  │
  ▼
test (JUnit + JaCoCo)
  │
  ▼
sonar (SonarQube + cobertura)
  │
  ▼
build (./gradlew bootJar)
  │
  ▼
docker (Multi-stage build → GHCR)
  │
  ▼
security (Trivy: CRITICAL/HIGH → bloquea pipeline)
  │
  ▼
deploy:staging (automático en develop)
  │
  ▼ [aprobación manual]
deploy:production (main)
```

**Shift-Left Security**: la seguridad se verifica en etapas tempranas (test/build)
en lugar de después del despliegue. Trivy escanea la imagen Docker antes de que
llegue a producción.

**Multi-stage Docker build** — por qué:
```dockerfile
# Etapa 1: imagen con JDK (500MB) — solo para compilar
FROM eclipse-temurin:21-jdk-alpine AS builder
RUN ./gradlew bootJar

# Etapa 2: imagen con solo JRE (150MB) — para producción
FROM eclipse-temurin:21-jre-alpine
COPY --from=builder app.jar .
USER banking:banking  # OWASP A05: usuario no-root
```
Resultado: imagen de producción sin código fuente, sin Gradle, sin JDK.

---

## 5. Infraestructura AWS con Terraform (IaC)

```
Internet → ALB (TLS 1.3) → ECS Fargate (microservicios)
                               ↕
                    VPC privada (subnets privadas)
                    ├── RDS PostgreSQL (ms-account, ms-transaction, ms-loan)
                    ├── ElastiCache Redis (caché + rate limiting)
                    ├── MSK Kafka (eventos de dominio)
                    ├── DocumentDB (ms-fraud, ms-notification)
                    └── Secrets Manager (contraseñas, JWT secret)
```

**Por qué Terraform sobre CloudFormation**:
- Multicloud (AWS, GCP, Azure con el mismo lenguaje)
- Plan antes de Apply (revisas los cambios antes de ejecutarlos)
- State file (Terraform conoce el estado actual de la infra)
- Módulos reutilizables de la comunidad
- HCL más legible que YAML/JSON de CloudFormation

---

## 6. Seguridad OWASP Top 10

| Riesgo OWASP | Mitigación en el proyecto |
|---|---|
| A01 - Broken Access Control | JWT validado en gateway para cada petición; `@PreAuthorize` por rol |
| A02 - Cryptographic Failures | BCrypt cost=12 para passwords; JWT HS256 con clave >32 chars; TLS en ALB |
| A03 - Injection | R2DBC/JPA con queries parametrizadas (nunca concatenación de strings SQL) |
| A05 - Security Misconfiguration | Actuator expone solo `/health`, `/info`, `/metrics`; usuario no-root en Docker |
| A06 - Vulnerable Components | Trivy escanea CRITICAL/HIGH en CI/CD — bloquea el pipeline si encuentra |
| A07 - Authentication Failures | Rate limiting 100 req/s en gateway; BCrypt lento protege brute force |

---

## 7. Reactive Manifesto — 4 pilares

El manifiesto define que un sistema reactivo debe ser:

1. **Responsive (Responsivo)**: responde en tiempo definido.
   → WebFlux con Netty nunca bloquea threads esperando I/O.
   → SLA: p99 < 200ms para consulta de saldo.

2. **Resilient (Resiliente)**: se recupera ante fallos.
   → Circuit Breaker en gateway: falla rápido y se recupera solo.
   → Retry con backoff exponencial: 3 intentos con espera creciente.

3. **Elastic (Elástico)**: escala según demanda.
   → ECS Fargate escala horizontal automáticamente.
   → Kafka consumer groups: más pods = más particiones procesadas en paralelo.

4. **Message-driven (Orientado a mensajes)**: comunicación asíncrona.
   → Kafka para eventos de dominio entre microservicios.
   → RabbitMQ para notificaciones push.
   → RSocket para streaming en tiempo real.

---

## 8. ArchUnit — Validación de Clean Architecture

```java
// Valida que el dominio no dependa de infraestructura
@ArchTest
static final ArchRule domain_no_depends_on_infrastructure =
    noClasses().that().resideInAPackage("..model..")
        .should().dependOnClassesThat()
        .resideInAnyPackage("..r2dbc..", "..jpa..", "..redis..", "..kafka..");

// Valida que los UseCases no dependan de entry-points
@ArchTest
static final ArchRule usecase_no_depends_on_entry_points =
    noClasses().that().resideInAPackage("..usecase..")
        .should().dependOnClassesThat()
        .resideInAPackage("..api..", "..websocket..", "..soap..");
```

Ejecutar con: `./gradlew validateStructure`
