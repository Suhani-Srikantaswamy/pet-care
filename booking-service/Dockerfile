FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/booking-service.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
