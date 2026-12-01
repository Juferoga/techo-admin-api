FROM maven:3.9.16-eclipse-temurin-21 AS commons-repository
WORKDIR /commons
COPY --from=commons pom.xml ./
COPY --from=commons src/main ./src/main
RUN mvn --batch-mode --no-transfer-progress -Dmaven.repo.local=/repository -Dmaven.test.skip=true install

FROM maven:3.9.16-eclipse-temurin-21 AS base
WORKDIR /app
COPY --from=commons-repository /repository/co/techo /root/.m2/repository/co/techo
COPY pom.xml ./

FROM base AS wrapper-generate
RUN mvn --batch-mode --no-transfer-progress \
    org.apache.maven.plugins:maven-wrapper-plugin:3.3.4:wrapper \
    -Dtype=only-script \
    -Dmaven=3.9.16 \
    -DdistributionSha256Sum=5af3b743dd8b876b5c45da33b676251e5f1687712644abb4ee519ca56e1d89ce

FROM scratch AS wrapper
COPY --from=wrapper-generate /app/mvnw /app/mvnw.cmd /
COPY --from=wrapper-generate /app/.mvn /.mvn

FROM base AS sources
RUN mvn --batch-mode --no-transfer-progress quarkus:go-offline
COPY src ./src

FROM sources AS test
COPY openapi ./openapi
RUN mvn --batch-mode --no-transfer-progress verify

FROM sources AS package
RUN mvn --batch-mode --no-transfer-progress package -Dmaven.test.skip=true

FROM eclipse-temurin:21.0.13_9-jre-alpine
RUN addgroup -S -g 10001 techo && adduser -S -u 10001 -G techo techo
WORKDIR /opt/techo
COPY LICENSE ./
COPY --from=package /app/target/quarkus-app/lib ./lib
COPY --from=package /app/target/quarkus-app/quarkus-run.jar ./
COPY --from=package /app/target/quarkus-app/app ./app
COPY --from=package /app/target/quarkus-app/quarkus ./quarkus
USER 10001:10001
EXPOSE 8102
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+ExitOnOutOfMemoryError", "-jar", "quarkus-run.jar"]
