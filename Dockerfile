# syntax=docker/dockerfile:1

############ Stage 1: build the jar (JDK + Maven, thrown away afterwards) ############
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY . .
RUN chmod +x mvnw

# --mount=type=cache keeps ~/.m2 between builds: dependencies download only once
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    ./mvnw -B -q package -DskipTests \
 && cp target/*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

############ Stage 2: run (small JRE image, no build tools, no source) ############
FROM eclipse-temurin:21-jre
WORKDIR /app

# never run as root inside the container
RUN groupadd --system spring && useradd --system --gid spring spring
USER spring

# least-changing layers first: a code change rebuilds only the small "application" layer
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

# size the heap from the container's memory limit, not the host's RAM
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]
