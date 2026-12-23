# Maven Java 포매터 설정

- 결정일: 2026-12-09
- 선택한 방식: Maven + Spotless + google-java-format, 설정은 프로젝트 `pom.xml`에 보관
- 결정 당시에는 설정 예시만 준비했다.
- 2026-12-23 확인 — [프로젝트 pom.xml](../../backend/pom.xml)과 [CI](https://github.com/khanna01/BILIM/blob/main/.github/workflows/ci.yml)는 Java 21을 사용한다. 두 곳 모두 Spotless 실행을 등록하지 않았다. 아래는 도입을 위한 예시다.

## 정한 규칙

| 항목 | 결정 |
|---|---|
| 실행 도구 | Spotless Maven Plugin |
| 실제 Java 포매터 | google-java-format |
| 기준 설정 위치 | 실제 프로젝트의 pom.xml |
| 버전 관리 | Spotless와 포매터 버전을 명시적으로 고정하고 팀원이 함께 변경 |
| 적용 시점 | 커밋 전 `spotless:apply`, PR에서 `spotless:check` 검사 |
| IDE | 자유롭게 선택. 최종 포맷 기준은 Maven 실행 결과 |

## 이 예시의 적용 전제

이 예시는 Spotless 3.12.0, google-java-format 2.0.0을 고정했다. Maven을 실행하는 환경은 **JDK 21 이상**으로 준비한다. 프로젝트의 실제 Java 버전과 CI JDK는 적용 전 확인해야 하며, 이 문서가 애플리케이션의 Java 버전을 변경하는 것은 아니다.

추가 기본값은 GOOGLE 스타일(블록 들여쓰기 공백 2칸), UTF-8, LF다. 앞서 설명에 사용했던 4칸 들여쓰기는 예시였으며 이 설정의 결과는 2칸이다. 비공백 코드 정리 동작은 `cleanup=false`로 끈다. 포매터는 계층 역할·변수 의미·와일드카드 import 금지 등 모든 코드 규칙을 검사하는 도구가 아니다.

## 1. 실행 환경 확인

`pom.xml`과 Maven Wrapper가 있는 디렉터리에서 실행한다.

```bash
./mvnw -version
```

출력의 Java version이 JDK 21 이상인지 확인한다. IDE의 프로젝트 SDK와 Maven 실행 JDK가 다를 수 있으므로 Maven 출력이 기준이다.

Windows PowerShell에서는 `./mvnw` 대신 `.\mvnw.cmd`를 사용한다. Wrapper가 없다면 설치된 Maven의 `mvn -version`을 확인하고 이후 명령도 `mvn`으로 실행한다. 팀 공용 Wrapper 도입은 별도로 진행한다.

## 2. pom.xml에 플러그인 추가

**기존 `<build><plugins>` 안에 아래 `<plugin>` 하나를 추가한다.** 기존 Spring Boot 플러그인은 유지한다. `<build>`나 `<plugins>`가 이미 있으면 중복 생성하지 않는다. `<dependencies>` 또는 `<pluginManagement>`에만 넣지 않는다.

```xml
<!-- 기존 pom.xml의 build/plugins 안에 추가하는 조각입니다. 전체 pom.xml이 아닙니다. -->
<plugin>
  <groupId>com.diffplug.spotless</groupId>
  <artifactId>spotless-maven-plugin</artifactId>
  <version>3.12.0</version>
  <configuration>
    <encoding>UTF-8</encoding>
    <lineEndings>UNIX</lineEndings>
    <java>
      <includes>
        <include>src/main/java/**/*.java</include>
        <include>src/test/java/**/*.java</include>
      </includes>
      <googleJavaFormat>
        <version>2.0.0</version>
        <style>GOOGLE</style>
        <cleanup>false</cleanup>
      </googleJavaFormat>
    </java>
  </configuration>
  <executions>
    <execution>
      <id>spotless-check</id>
      <phase>verify</phase>
      <goals>
        <goal>check</goal>
      </goals>
    </execution>
  </executions>
</plugin>
```

[플러그인 조각 파일](./examples/spotless-plugin.xml)도 복사해 사용할 수 있다. 이 파일은 독립 실행 가능한 pom.xml이 아니며, 실제 기준은 프로젝트 pom.xml에 반영한 설정이다.

이 설정은 main/test Java 소스만 대상으로 한다. Vue·SQL·XML까지 포맷하지는 않는다. 생성 코드가 이 경로에 들어온다면 해당 디렉터리를 excludes로 제외한다.

## 3. 첫 적용

```bash
# 포맷에 맞게 파일 수정
./mvnw spotless:apply

# 어떤 내용이 바뀌었는지 확인
git diff

# 수정 없이 포맷 검사
./mvnw spotless:check
```

첫 실행은 플러그인과 포매터를 다운로드하므로 네트워크 연결이 필요하다. 최초 포맷 변경은 기능 구현과 분리해 커밋한다. 예: `style: Java 공통 포매터 적용`.

## 4. 평소 작업 순서

```text
코드 작성 → spotless:apply → 변경 내용 확인 → 테스트 → 커밋 → PR
```

설정에 verify 단계를 연결했으므로 다음 명령은 프로젝트에 설정된 테스트·검증과 포맷 검사를 수행한다.

```bash
./mvnw verify
```

- `apply`: 파일을 자동 수정한다. 테스트를 대신하지 않는다.
- `check`: 파일을 수정하지 않고 위반 시 실패한다.
- `verify`: 프로젝트의 빌드·테스트 흐름을 실행하고 포맷도 검사한다. DB가 필요한 테스트는 해당 환경이 별도로 준비되어야 한다.
- 저장할 때 자동 포맷되는 설정은 아니다. IDE 저장 시 실행은 선택 사항이다.

## 5. GitHub PR 검사 연결

포매터 검사를 도입하면 현재 CI에 JDK 준비 후 다음 명령을 실행하는 단계를 추가한다.

```yaml
- name: Check Java formatting
  run: ./mvnw -B spotless:check
```

위 코드는 **기존 워크플로 steps에 넣는 조각**이며 독립 워크플로가 아니다. checkout, 프로젝트에 맞는 JDK 설치, 실행 디렉터리 설정이 선행되어야 한다. 예를 들어 pom.xml이 backend/에 있으면 해당 디렉터리에서 실행하도록 맞춘다.

이후 main의 병합 규칙에서 이 검사 결과를 필수로 지정한다. 이 예시에는 브랜치 보호 설정이 포함되지 않는다. CI에서 apply로 자동 수정·커밋하기보다는 check로 실패를 알려 로컬에서 고치도록 한다.

## 6. 자주 확인할 점

| 상황 | 확인 방법 |
|---|---|
| 포맷 검사 실패 | apply → diff 확인 → 다시 check → 커밋 |
| JDK 관련 오류 | Maven -version의 JDK 확인. Java 버전이 다르면 호환 조합부터 조정 |
| IDE 정렬과 Maven 결과가 다름 | IDE 기본 정렬과 서로 덮어쓰지 않도록 설정. Maven 결과를 최종 기준으로 사용 |
| 플러그인을 찾을 수 없음 | 실제 pom.xml의 build/plugins 위치, 실행 경로, 다운로드 환경 확인 |
| 팀원마다 결과가 다름 | pom.xml의 버전·스타일, Maven 실행 JDK, 저장하지 않은 파일 확인 |

## 검증 범위와 출처

설정 조각의 XML 구조와 문서 링크를 점검했다. 실제 프로젝트와 Maven 실행 검증은 수행하지 않았으므로 프로젝트 적용 후 apply/check로 확인한다.

- [Spotless Maven 공식 설정](https://github.com/diffplug/spotless/tree/main/plugin-maven)
- [google-java-format 실행 환경 및 스타일](https://github.com/google/google-java-format)
