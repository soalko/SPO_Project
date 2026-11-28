# Многоэтапная сборка REST API: в итоговом образе только JRE и jar.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY config config
COPY src src
# GUI входит в общий исходный проект. Для компиляции API используем доступный
# Linux-артефакт JavaFX, а из серверного jar графические библиотеки исключаем.
RUN mvn -B -ntp -Djavafx.platform=linux -Dspring-boot.excludeGroupIds=org.openjfx -DskipTests -Dcheckstyle.skip -Dpmd.skip -Djacoco.skip package

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get -y upgrade && rm -rf /var/lib/apt/lists/*
RUN groupadd --system app && useradd --system --gid app --uid 1001 app
WORKDIR /app
COPY --from=build /build/target/railway-booking.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
