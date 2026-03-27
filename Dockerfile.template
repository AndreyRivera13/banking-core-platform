# =============================================================================
# Multi-Stage Build — Banking Core Platform
# Copiar este Dockerfile en la raíz de cada microservicio
# =============================================================================

# ── Etapa 1: Build ────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /app

# Copiar wrapper y archivos de configuración primero (cache layer)
COPY gradlew .
COPY gradle/ gradle/
COPY *.gradle .
COPY **/build.gradle .

# Descargar dependencias (aprovecha cache de Docker)
RUN ./gradlew dependencies --no-daemon -q 2>/dev/null || true

# Copiar código fuente y compilar
COPY . .
RUN ./gradlew bootJar --no-daemon -x test

# ── Etapa 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Usuario no-root (OWASP A05 - Security Misconfiguration)
RUN addgroup -S banking && adduser -S banking -G banking
USER banking:banking

# Solo el JAR final (sin código fuente ni herramientas de build)
COPY --from=builder /app/applications/app-service/build/libs/*.jar app.jar

# Flags JVM optimizados para contenedores
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 \
               -XX:+ExitOnOutOfMemoryError \
               -XX:+UseContainerSupport \
               -Djava.security.egd=file:/dev/./urandom"

# Health check integrado
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
