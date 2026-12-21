# 1단계: 빌드. jar는 CPU 종류와 무관하므로 빌드하는 컴퓨터의 CPU로 돌린다.
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /build

# 의존성을 먼저 받아 두면 소스만 바뀌었을 때 다시 받지 않는다.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -q dependency:go-offline

COPY src src
# 테스트는 PR 단계에서 따로 돌린다.
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -q package -DskipTests \
    && mv target/bilim-*.jar /app.jar && mkdir /uploads

# 2단계: 실행. 파일 복사만 하므로 다른 CPU용 이미지도 그대로 만들 수 있다.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app.jar ./app.jar
# 빈 볼륨은 이 폴더의 소유자를 물려받는다. 그래야 일반 사용자로 사진을 쓸 수 있다.
COPY --from=build --chown=10001:10001 /uploads ./uploads

# root가 아닌 사용자로 실행한다.
USER 10001:10001
# 큰 사진을 펼칠 때 Java 힙 밖에서 쓴 메모리가 스레드마다 남아 쌓이지 않게 한다. 없으면 768MB를 넘어 꺼질 수 있다.
ENV MALLOC_ARENA_MAX=2
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
