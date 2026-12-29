# CLAUDE.md

TEXHOL(홀덤펍 예약·게임 운영 관리)의 백엔드 레포. `texhol-agents` 팀의 `back-end` 에이전트가 담당한다.

- 기획 `../texhol-prd/`, 디자인 `../texhol-design/`, 프론트 `../texhol/`은 읽기 전용 참조다.
- API 계약의 기준은 `api/src/main/resources/schema/`의 GraphQL 스키마다. 바꾸면 front-end에게 알린다.
- 제품 요구사항은 `TEXHOL.md`, 엔티티와 상태 전이는 `ENTITY_DIAGRAM.md`, DDL은 `schema/texhol_ddl.sql`에 있다.

## 빌드와 테스트

```bash
./gradlew build
./gradlew test
./gradlew :domain:test
./gradlew koverHtmlReport
```

- Java 21
- 내부 라이브러리 `eunoia`(GitHub Packages)를 받으려면 `GITHUB_ACTOR`, `GITHUB_TOKEN` 환경 변수가 필요하다.
- 빌드 버전이 git 커밋 해시라서 커밋이 하나 이상 있어야 한다.

## 구조

Kotlin 2.3 / Spring Boot 4 멀티 모듈.

- `api`: 진입점(`LomeoneApiApplication`), DGS GraphQL data fetcher, `application.yaml`
- `domain`: `com.lomeone.texhol`의 `store`, `player`, `game`, `reservation`. 엔티티, use case 서비스, repository interface, 도메인 예외. 공용 `AuditEntity`
- `infrastructure`: texhol 데이터소스(MySQL primary/read-only), AWS Secrets Manager 설정

## 규칙

- `main`에 직접 커밋·push하지 않는다. 브랜치 → PR, 머지는 사용자가 한다.
- 공개 레포다. 비밀값과 개인 정보는 커밋하지 않는다.
- 테스트는 Kotest. 커버리지는 Kover.
- QueryDSL Q-class는 KSP가 생성한다. 직접 고치지 않는다.
- 트랜잭션은 `@TexholTransactional`을 쓴다.
- DGS 생성 타입의 패키지는 `com.lomeone.generated`다.
