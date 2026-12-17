# ==============================================================================
# Stage 1: Build con Maven + JDK 21 (aprovecha caché de capas de Docker)
# ==============================================================================
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build

WORKDIR /app

# 1. Copiar primero pom.xml para cachear dependencias en Render
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# 2. Copiar código fuente y empaquetar el fat JAR
COPY src ./src
RUN mvn -B clean package -DskipTests

# ==============================================================================
# Stage 2: Runtime mínimo JRE 21 optimizado para Render (512 MB RAM Free/Starter)
# ==============================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Usuario no-root por seguridad
RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=build /app/target/agentic-java-demo-*.jar app.jar
RUN chown spring:spring /app/app.jar

USER spring:spring

# Render inyecta PORT dinámicamente (por defecto 10000)
ENV PORT=10000
# Ajuste de memoria seguro para contenedores de 512 MB en Render
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"
# Por defecto arranca en modo mock sin coste; cambia a openai-compatible en las env vars de Render
ENV AGENTIC_LLM_PROVIDER=mock

EXPOSE 10000

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=$PORT -jar /app/app.jar"]
