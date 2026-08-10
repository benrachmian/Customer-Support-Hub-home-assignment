# ---------- build ----------
FROM eclipse-temurin:17-jdk AS build

WORKDIR /build

# Dependencies are copied and resolved before the source, so editing a Java file
# does not invalidate the layer holding the downloaded Maven repository.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src/ src/
# Tests need no database here, but they run in CI rather than on every image
# build; -DskipTests keeps rebuilds fast.
RUN ./mvnw -B clean package -DskipTests


# ---------- run ----------
# JRE, not JDK: a compiler in production is attack surface with no purpose.
FROM eclipse-temurin:17-jre

WORKDIR /app

RUN groupadd --system spring && useradd --system --gid spring spring

# Ownership is set during the copy. A separate RUN chown would rewrite the whole
# jar into a second layer, shipping it twice.
COPY --from=build --chown=spring:spring /build/target/*.jar app.jar

# A container breakout starts from whatever user the process runs as.
USER spring

EXPOSE 8080

# The JVM sees the container's memory limit, not the host's, so a percentage is
# more useful than a fixed -Xmx.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

# exec makes java PID 1, so docker stop delivers SIGTERM to the JVM and Spring
# shuts down gracefully instead of being killed after the timeout.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
