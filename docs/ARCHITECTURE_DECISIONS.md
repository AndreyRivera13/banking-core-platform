# Architecture Decision Records — Banking Core Platform

Decisiones técnicas documentadas con contexto y justificación.

---

## ADR-001: Scaffold de Bancolombia como base

**Decisión:** Usar el plugin `co.com.bancolombia.cleanArchitecture` para generar la estructura.

**Por qué:**
- Es el estándar real en Bancolombia — el evaluador lo reconoce
- Genera automáticamente la estructura de Clean Architecture multi-módulo
- El plugin `generateDrivenAdapter` y `generateEntryPoint` crean los adapters correctamente
- Valida la arquitectura con `validateStructure`

**Comandos usados:**
```bash
./gradlew ca   --package=co.com.banking.loan --type=reactive --name=Loan --java-version=21
./gradlew gep  --type=webflux --authorization=true
./gradlew gep  --type=rsocket
./gradlew gda  --type=r2dbc
./gradlew gda  --type=asynceventbus --eda=true --tech=kafka
./gradlew gm   --name=Loan
./gradlew guc  --name=RequestLoan
./gradlew gat  # BDD acceptance tests
```

---

## ADR-002: PostgreSQL (CP) para transacciones, MongoDB (AP) para fraude

**Decisión:** Usar diferentes BDs según el teorema CAP y el tipo de dato.

**Por qué PostgreSQL en ms-transaction y ms-account (CP):**
- Un saldo bancario NUNCA puede ser incorrecto — consistencia es crítica
- ACID es obligatorio para transferencias (atomicidad débito+crédito)
- SAVEPOINT permite recuperación parcial sin revertir toda la transacción
- R2DBC: driver reactivo que no bloquea threads del event loop

**Por qué MongoDB en ms-fraud y ms-notification (AP):**
- Una alerta de fraude con 2s de retraso es aceptable — disponibilidad primero
- Esquema flexible: cada alerta puede tener campos distintos según el tipo de fraude
- Alto volumen de escritura sin JOINs complejos
- Eventual consistency OK para notificaciones

---

## ADR-003: Kafka para eventos de dominio, RabbitMQ para notificaciones

**Decisión:** Usar ambos brokers con responsabilidades distintas.

**Kafka:**
- Retención de días: si ms-fraud está caído, procesa al volver (offset replay)
- FIFO por partición: las transacciones de una cuenta se analizan en orden cronológico
- Consumer groups: múltiples pods de ms-fraud comparten la carga (escala horizontal)
- Consumer pull: backpressure natural

**RabbitMQ:**
- TTL (1 hora): una notificación de transferencia de hace 2 horas ya no tiene valor
- Dead Letter Queue: notificaciones fallidas van a DLQ para reintento manual
- Routing key pattern `#.notification`: cualquier servicio puede publicar notificaciones
- Push a consumers: ideal para notificaciones donde la latencia importa

---

## ADR-004: RSocket en ms-fraud-service

**Decisión:** Usar RSocket para el streaming de alertas críticas.

**Por qué no REST + polling:**
- Polling cada X segundos: no es tiempo real, consume recursos innecesariamente
- Server-Sent Events: unidireccional, sin backpressure

**Por qué RSocket:**
- Request-Stream: el cliente se suscribe UNA vez, recibe alertas indefinidamente
- Backpressure nativo: el dashboard de fraude controla cuántas alertas procesa
- Binario: más eficiente que JSON para alto volumen de alertas
- Una sola conexión TCP para múltiples streams (multiplexing)

---

## ADR-005: SOAP en ms-transaction-service

**Decisión:** Implementar SOAP como servidor Y cliente.

**Contexto bancario real:**
- El sistema ACH (Automated Clearing House) de Colombia usa SOAP
- Los bancos corresponsales tienen sistemas legacy que solo hablan SOAP
- No podemos pedirles que cambien su protocolo

**Implementación:**
- Servidor: `@Endpoint` con `@PayloadRoot` — Spring-WS genera el WSDL automáticamente
- Cliente: `WebServiceGatewaySupport` — marshalSendAndReceive maneja XML ↔ Java
- JAXB: serialización/deserialización automática de XML

---

## ADR-006: Virtual Threads (Java 21)

**Decisión:** Habilitar Virtual Threads en Spring MVC (ms-transaction usa MVC intencional).

**Por qué:**
- Platform threads: máx ~1000 por JVM, ~2MB de stack cada uno
- Virtual threads: millones por JVM, ~1KB de stack
- Al bloquearse en I/O, liberan el platform thread subyacente → sin desperdicio
- Código imperativo con performance similar a WebFlux para I/O
- Contraste intencional: ms-transaction usa MVC + Virtual Threads vs WebFlux en los demás

```yaml
spring.threads.virtual.enabled: true
```
