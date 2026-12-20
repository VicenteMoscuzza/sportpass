# ---------- build: compila el jar con Maven ----------
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app

# Primero solo el pom: las dependencias quedan en caché mientras no cambie.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- runtime: solo el JRE y el jar ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# apk upgrade: parches de seguridad del sistema base (openssl, busybox...) publicados
# después de la imagen de Temurin; Trivy los marca si faltan.
# Después, un usuario sin privilegios para correr la app.
RUN apk upgrade --no-cache \
    && addgroup -S sportpass && adduser -S sportpass -G sportpass \
    && apk add --no-cache tzdata
USER sportpass

COPY --from=build /app/target/*.jar app.jar

ENV TZ=America/Argentina/Buenos_Aires
# Plan gratis de Render: 512 MB. La JVM usa como máximo el 75% para el heap;
# SerialGC y menos hilos consumen menos memoria en máquinas chicas.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
