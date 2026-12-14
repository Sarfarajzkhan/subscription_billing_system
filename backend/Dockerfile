# ---- build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY . .
RUN chmod +x mvnw && ./mvnw -q -DskipTests package

# ---- run stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/subscription-main/target/subscription-main-1.0.0.jar app.jar
RUN useradd --create-home appuser
USER appuser
# Small-container friendly JVM settings (fits a 512 MB free instance)
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8083
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
