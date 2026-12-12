# syntax=docker/dockerfile:1
# Imagen del backend en dos etapas: se compila con el JDK y se ejecuta solo con el JRE.
# El contexto de construcción es la RAÍZ del repositorio, porque el pom.xml copia las
# migraciones desde ../database-mysql/migraciones:
#   docker build -f backend-springboot/Dockerfile -t agenda-backend .

# ---------- 1. Compilación ----------
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app/backend-springboot

# Primero solo el wrapper y el pom: las dependencias quedan en caché mientras no cambien
COPY backend-springboot/mvnw backend-springboot/pom.xml ./
COPY backend-springboot/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY database-mysql/migraciones /app/database-mysql/migraciones
COPY backend-springboot/src src
# Las pruebas corren en CI (necesitan Docker para Testcontainers); aquí solo se empaqueta
RUN ./mvnw -q -B package -Dmaven.test.skip=true \
 && cp target/agenda-backend-*.jar /app/agenda-backend.jar

# ---------- 2. Ejecución ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Usuario sin privilegios: si alguien comprometiera la app, no sería root en el contenedor
RUN groupadd --system agenda && useradd --system --gid agenda --no-create-home agenda
COPY --from=compilacion --chown=agenda:agenda /app/agenda-backend.jar app.jar
USER agenda

ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=America/Lima \
    # Pensado para planes gratuitos de 512 MB: la JVM usa hasta el 75 % de la memoria del
    # contenedor y un recolector de basura simple que consume poco
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health" > /dev/null || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
