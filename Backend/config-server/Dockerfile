# Image Docker de config-server (utilisee par docker-compose.yml a la racine du depot)
# Etape 1 : compilation Maven (le cache ~/.m2 est garde entre deux builds)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q -DskipTests package

# Etape 2 : image d'execution legere (JRE seul), lancee avec un utilisateur sans droits
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 wellnest
COPY --from=build /app/target/*.jar app.jar
USER wellnest
EXPOSE 8890
ENTRYPOINT ["java", "-jar", "app.jar"]
