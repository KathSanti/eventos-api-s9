# Etapa 1: compilar el .jar con Maven
# --platform=$BUILDPLATFORM: compila en la CPU del runner; el .jar sirve en cualquier CPU
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /code
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp -DskipTests package

# Etapa 2: imagen final, solo con Java (JRE) y el .jar
FROM eclipse-temurin:21-jre
WORKDIR /app
# La app no corre como root dentro del contenedor
RUN addgroup --system app && adduser --system --ingroup app app
COPY --from=build --chown=app:app /code/target/ms-compras-*.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
