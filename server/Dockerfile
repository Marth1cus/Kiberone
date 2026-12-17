FROM gradle:8.9-jdk17 AS build
WORKDIR /home/gradle/server
COPY settings.gradle.kts build.gradle.kts ./
COPY src ./src
RUN gradle shadowJar --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process

FROM eclipse-temurin:17-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --create-home kiberzapis
WORKDIR /app
COPY --from=build /home/gradle/server/build/libs/kiberzapis-server-1.0.0-all.jar /app/kiberzapis-server.jar
USER kiberzapis
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/kiberzapis-server.jar"]
