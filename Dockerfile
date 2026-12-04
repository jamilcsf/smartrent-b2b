# SmartRent B2B: imagem de producao (usada pelo Render, ver render.yaml).
# Etapa 1 compila com Maven + JDK 17; etapa 2 roda so o .jar num JRE 17 enxuto.

FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /build
# Dependencias primeiro: so rebaixam quando o pom.xml muda.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Os testes rodam no CI/local; aqui so se empacota.
RUN mvn -B -q -DskipTests package \
    && cp target/smartrent-b2b-*.jar /build/app.jar

FROM eclipse-temurin:17.0.13_11-jre
# FFmpeg: sem ele o processamento de video cai no modo basico, que NAO remove metadados
# (inclusive localizacao). Com o binario no PATH a aplicacao o usa sozinha.
RUN apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --create-home --home-dir /app smartrent
WORKDIR /app
COPY --from=build /build/app.jar app.jar
# Midias em disco local (MidiaStorageDisco). Em plano gratuito o disco e efemero: some a cada deploy.
ENV MIDIA_DIRETORIO=/app/dados/midias
RUN mkdir -p /app/dados/midias && chown -R smartrent:smartrent /app
USER smartrent

# Memoria ajustada para instancias de 512 MB (plano gratuito do Render), onde um heap de 70% somado ao que a JVM
# usa fora dele estourava o limite na subida:
#   -Xmx200m                    teto do heap; o restante fica para metaspace, codigo compilado, pilhas e FFmpeg
#   -Xss512k                    pilha menor por thread
#   ReservedCodeCacheSize=48m e TieredStopAtLevel=1   menos memoria de compilacao e subida mais rapida
#   UseSerialGC                 coletor com o menor custo de memoria
#   MALLOC_ARENA_MAX=2          evita que a glibc reserve uma arena por nucleo do host
# Numa instancia maior, defina JAVA_TOOL_OPTIONS no ambiente (substitui este valor), por exemplo
# JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70. Nao coloque opcoes de memoria no ENTRYPOINT: a linha de comando
# venceria a variavel.
ENV JAVA_TOOL_OPTIONS="-Xmx200m -Xss512k -XX:ReservedCodeCacheSize=48m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC" \
    MALLOC_ARENA_MAX=2

# O Render informa a porta em PORT; localmente cai em 8080.
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-8080} -jar app.jar"]
