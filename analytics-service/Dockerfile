# syntax=docker/dockerfile:1
# Image de analytics-service, construite en 2 étapes (multi-stage) :
#   1) "build"   : Maven + JDK 17 compile le code et produit le .jar (les outils restent dans cette étape) ;
#   2) "runtime" : seulement un JRE 17 Alpine + l'application => image finale légère.

# ---------- Étape 1 : compilation ----------
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
# Le dépôt Maven (/root/.m2) est un cache partagé entre les builds : les dépendances ne sont téléchargées qu'une fois.
# Les tests sont lancés à part (mvn test) ; ici on fabrique seulement l'image.
# On découpe le .jar en couches puis on efface target/ dans la même étape : moins de place sur le disque.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && java -Djarmode=layertools -jar target/*.jar extract --destination layers \
 && rm -rf target

# ---------- Étape 2 : exécution ----------
FROM eclipse-temurin:17-jre-alpine AS runtime
# On ne lance pas l'application en root.
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
# Les couches Spring Boot, de la moins changeante à la plus changeante (reconstruction rapide).
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./
USER app
EXPOSE 8095 9095
# Mémoire adaptée au conteneur ; arrêt propre si la mémoire manque (Docker le redémarre).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
# Les logs partent sur la sortie standard : "docker compose logs analytics-service".
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
