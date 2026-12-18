# Multi-stage build: the runtime image carries only the jar and a JRE.
FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -q -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN useradd --system --uid 1001 ticketdesk
WORKDIR /app
COPY --from=build /workspace/target/ticketdesk-*.jar app.jar
USER ticketdesk
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
