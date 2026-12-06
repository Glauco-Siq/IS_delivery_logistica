# Etapa 1: build com Maven e Java 21
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
# Dependencias primeiro: so baixa de novo quando o pom.xml muda
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY lombok.config .
COPY src src
RUN ./mvnw -B -q package -DskipTests

# Etapa 2: runtime so com a JRE, rodando sem root
FROM eclipse-temurin:21-jre-alpine
LABEL org.opencontainers.image.source="https://github.com/Glauco-Siq/IS_delivery_logistica" \
      org.opencontainers.image.description="Frota - Equipe 4 (Logistica)"
WORKDIR /app
RUN addgroup -S frota && adduser -S frota -G frota
COPY --from=build /app/target/frota-*.jar app.jar
USER frota
EXPOSE 8010
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
    CMD wget -qO- http://localhost:8010/saude > /dev/null || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
