# Cheat Sheet — Conceptos Clave para el Assessment

## PROTOCOLOS — Comparativa rápida

| Protocolo | Capa | Transporte | Formato | Modelo | Uso |
|---|---|---|---|---|---|
| REST | Aplicación | HTTP/1.1 | JSON | Req-Resp | APIs públicas |
| SOAP | Aplicación | HTTP | XML | Req-Resp | Sistemas legacy bancarios |
| WebSocket | Transporte | TCP | Binario/Texto | Bidireccional | Canal persistente |
| STOMP | Aplicación | WebSocket | Texto | Pub/Sub | Notificaciones en tiempo real |
| gRPC | Aplicación | HTTP/2 | Protobuf | 4 modelos | Comunicación interna |
| RSocket | Aplicación | TCP/WS | Binario | 4 modelos | Streaming reactivo |
| AMQP | Aplicación | TCP | Binario | Pub/Sub | RabbitMQ |
| GraphQL | Aplicación | HTTP | JSON | Req-Resp | Queries flexibles al cliente |

## COLAS — Diferencia clave

```
FIFO (Queue — LinkedList):        LIFO (Stack — ArrayDeque):
[A] → [B] → [C]                  [C] ← [B] ← [A]
 ↑                                              ↑
poll() = A (primero en llegar)    pop() = C (último en llegar)
Uso: revisión normal, justo       Uso: fraude crítico, urgente
```

## ACID vs BASE

| | ACID (PostgreSQL) | BASE (MongoDB) |
|---|---|---|
| **A** | Atomicidad: todo o nada | **B**asicamente disponible |
| **C** | Consistencia: estado válido | **S**tado suave (puede estar en transición) |
| **I** | Aislamiento: sin interferencia | **E**ventualmente consistente |
| **D** | Durabilidad: persistido en disco | — |

## CAP Theorem — Combinaciones posibles

```
          C (Consistencia)
         /
CP ────  No puedes tener los 3
         \
          P (Tolerancia particiones) ── AP
                    \
                     (sin P = CA, solo en sistemas no distribuidos)

CP → PostgreSQL, Zookeeper: saldo bancario, estado de préstamo
AP → MongoDB, Cassandra: feed de alertas, notificaciones
CA → Base de datos single-node (no distribuida)
```

## Reactive Manifesto — 4 pilares

```
Responsive  → responde en tiempo definido (WebFlux no bloquea)
Resilient   → se recupera de fallos (Circuit Breaker)
Elastic     → escala según demanda (Kafka consumer groups)
Message-driven → backpressure + asíncrono (Kafka, RSocket)
```

## Schedulers Reactor

```java
Schedulers.boundedElastic()  // I/O: BD, HTTP, caché (máx 10×cores)
Schedulers.parallel()        // CPU: cálculos (= núcleos CPU)
Schedulers.single()          // 1 thread: secuencial
Schedulers.immediate()       // Thread actual: sin cambio
```

## map() vs flatMap()

```java
// map: transformación síncrona → retorna T
Mono<String> name = customer.map(c -> c.getName());

// flatMap: transformación asíncrona → retorna Publisher<T>
Mono<Account> account = customerId.flatMap(id -> accountRepo.findById(id));
// Si usas map() aquí obtienes Mono<Mono<Account>> — incorrecto
```

## Patrones GoF — Resumen

### Creacionales
- **Factory Method** → `Loan.create()`: encapsula creación con invariantes
- **Builder** → `@Builder(toBuilder=true)`: copias inmutables
- **Singleton** → `@Service`: una instancia por contexto

### Estructurales
- **Adapter** → `LoanRepositoryAdapter`: adapta puerto a R2DBC
- **Facade** → `RequestLoanUseCase`: oculta BD + caché + Kafka
- **Proxy** → `@Transactional`: AOP envuelve el método
- **Decorator** → Resilience4j: añade CB/Retry sin cambiar lógica

### Comportamentales
- **Strategy** → `CreditPolicy`: intercambia política sin cambiar UseCase
- **Observer** → Kafka events: publica sin conocer consumidores
- **State** → `LoanStatus.canTransitionTo()`: máquina de estados
- **Chain of Responsibility** → filtros gateway: JWT→Rate→Route
- **Mediator** → RabbitMQ Exchange: media productores y consumidores

## Circuit Breaker — Estados

```
CLOSED ──(>50% fallan)──► OPEN ──(10s wait)──► HALF-OPEN
  ▲                         │                       │
  │                         │ (todas fallan rápido) │
  └─────(peticiones OK)─────────────────────────────┘
```

## Kafka vs RabbitMQ

| | Kafka | RabbitMQ |
|---|---|---|
| Modelo | Event log (retención larga) | Message broker (consume y elimina) |
| Consumo | Pull (consumer jala) | Push (broker empuja) |
| Orden | FIFO por partición | FIFO por cola |
| Replay | Sí (rewind offset) | No |
| Uso | Eventos de dominio | Notificaciones punto-a-punto |

## DDD — Conceptos

```
Aggregate Root: entidad principal con identidad + controla invariantes
Value Object:   sin identidad, inmutable, comparado por valor
Domain Service: lógica de negocio que no pertenece a ninguna entidad
Port (interface): contrato que el dominio define, la infra implementa
Adapter:        implementación concreta de un port
Bounded Context: límite del dominio (cada microservicio = 1 bounded context)
```

## Clean Architecture — Regla de dependencia

```
domain/model  ←  domain/usecase  ←  infrastructure/entry-points
                                 ←  infrastructure/driven-adapters
```
Las flechas apuntan SIEMPRE hacia el dominio.
El dominio no importa nada de Spring, PostgreSQL ni Kafka.

## Estrategias de Caché

```
Cache-Aside:   App → Caché → MISS → App → BD → Caché (app controla todo)
Read-Through:  App → Caché → Caché → BD (caché controla la carga)
Write-Through: App → BD + Caché (siempre en ambos, síncrono)
Write-Behind:  App → Caché → (async) → BD (responde antes de persistir)
```

## Comandos del scaffold de Bancolombia

```bash
# Crear proyecto
./gradlew ca --package=co.com.banking.loan --type=reactive --name=Loan --java-version=21

# Generar modelo de dominio
./gradlew gm --name=Loan
./gradlew gm --name=LoanAmount

# Generar caso de uso
./gradlew guc --name=RequestLoan

# Generar entry points
./gradlew gep --type=webflux --authorization=true
./gradlew gep --type=rsocket
./gradlew gep --type=kafka
./gradlew gep --type=generic --name=SoapEndpoint
./gradlew gep --type=asynceventhandler --eda=true --tech=rabbitmq

# Generar driven adapters
./gradlew gda --type=r2dbc
./gradlew gda --type=jpa
./gradlew gda --type=mongodb
./gradlew gda --type=redis --mode=template
./gradlew gda --type=asynceventbus --eda=true --tech=kafka
./gradlew gda --type=restconsumer --url=http://service:8080

# Generar pipeline CI/CD
./gradlew gpl --type=github

# Generar tests de aceptación BDD
./gradlew gat

# Validar arquitectura Clean Architecture
./gradlew validateStructure
```
