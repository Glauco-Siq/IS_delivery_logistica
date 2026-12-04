# ---------- Etapa 1: build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Baixa as dependências primeiro para aproveitar o cache do Docker:
# enquanto o pom.xml não mudar, o próximo build não baixa tudo de novo.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Os testes rodam no CI (./mvnw verify); aqui só empacotamos.
RUN mvn -B -q package -DskipTests

# ---------- Etapa 2: execução ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Não roda como root dentro do container.
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /build/target/*.jar app.jar
USER app

EXPOSE 8011

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"

# Verifica só se a porta responde, para não depender da configuração
# de segurança (JWT da Equipe 1) que ainda vai ser feita.
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD bash -c '</dev/tcp/127.0.0.1/8011' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
