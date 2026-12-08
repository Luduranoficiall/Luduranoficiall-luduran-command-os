# Luduran Command OS — imagem de deploy (Render e qualquer host Docker).
#
# Multi-stage: compila com o JDK 17 (Java puro, zero dependencias) e roda
# so com o JRE 17, imagem final pequena.
#
# O servidor le a porta da variavel PORT (injetada pelo Render); sem PORT,
# usa 8080. Em nuvem publica o HTTPS e terminado pelo provedor (Render),
# por isso o bind e 0.0.0.0 sem keystore local — o trafego externo chega
# sempre por HTTPS e o trecho interno Render->conteiner e privado.
# A chave do Gemini (GEMINI_API_KEY) entra so por variavel de ambiente,
# nunca na imagem.

# ---------- stage 1: build ----------
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir -p out && javac -encoding UTF-8 -d out src/*.java

# ---------- stage 2: runtime ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY web ./web
EXPOSE 8080
CMD ["sh", "-c", "exec java -cp out LuduranCommandServer"]
