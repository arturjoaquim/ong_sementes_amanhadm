FROM maven:3.9.9-eclipse-temurin-21 AS builder

ENV LANG=C.UTF-8
ENV LC_ALL=C.UTF-8

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY src src

RUN mvn -B clean package -DskipTests

FROM gcr.io/distroless/java21-debian12:nonroot

WORKDIR /app

EXPOSE 8080

COPY --from=builder --chown=nonroot:nonroot /app/target/erp-0.0.1-SNAPSHOT.jar /app/erp-0.0.1-SNAPSHOT.jar

LABEL authors="artur"

USER nonroot:nonroot

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/erp-0.0.1-SNAPSHOT.jar"]
