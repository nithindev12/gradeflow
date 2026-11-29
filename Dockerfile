# GradeFlow API server (Spring Boot), for Render or any Docker host.
# Build context is the repository root: the server compiles the desktop app's
# shared code from src/main/java (everything except the Swing screens).

# ---------- build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY server/pom.xml server/pom.xml
RUN mvn -q -B -f server/pom.xml dependency:go-offline || true
COPY src/main/java src/main/java
COPY server/src server/src
RUN mvn -q -B -f server/pom.xml -DskipTests package

# ---------- run ----------
FROM eclipse-temurin:17-jre
# A Unicode font for PDF marksheets (the desktop app's PdfFonts looks for DejaVu on Linux)
RUN apt-get update \
    && apt-get install -y --no-install-recommends fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
RUN useradd --system --create-home gradeflow
USER gradeflow
WORKDIR /home/gradeflow
COPY --from=build /app/server/target/gradeflow-server.jar app.jar
# Free hosting plans have about 512 MB of memory
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -Djava.awt.headless=true"
EXPOSE 8080
CMD ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
