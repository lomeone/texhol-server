# TEXHOL Server

TEXHOL의 백엔드. 홀덤 매장, 게임 세션, 예약, 플레이어, 바이인/리바이를 관리하는 GraphQL API다.
상세 요구사항은 [TEXHOL.md](TEXHOL.md), 엔티티는 [ENTITY_DIAGRAM.md](ENTITY_DIAGRAM.md)를 본다.

## API 상태

v2로 옮기는 중이다. 지금 GraphQL로 열린 것은 로그인, 계정 관리, 게임 종류, 게임 열기·상태·영업 마감, 예약, 참가·리바이·아웃, 정정, 결제 현황이고, 공개 조회·매장 정보·봇 인증은 아직 없다. 계획은 [docs/v2/PLAN.md](docs/v2/PLAN.md).

## 구현된 도메인

현재 구현된 주요 도메인은 다음과 같습니다.

- 매장 생성 및 조회
- 플레이어 생성, 조회, find-or-create 흐름
- 매장별 게임 타입 생성
- 게임 세션 생성, 조회, 목록 조회, 상태 변경
- 예약 생성, 등록, 취소, 플레이어 변경, 조회
- 게임 엔트리 생성, 리바이 추가, 싯아웃 토글, 플레이어 변경, 결제 통계

중요한 비즈니스 규칙은 다음과 같습니다.

- 매장 이름은 중복될 수 없다.
- 플레이어 닉네임은 중복될 수 없다.
- 게임 타입 이름은 같은 매장 안에서 중복될 수 없다.
- 게임 세션은 매장, 게임 타입, 세션 번호 조합으로 중복될 수 없다.
- 예약은 게임 세션과 플레이어 조합으로 중복될 수 없다.
- 게임 엔트리는 게임 세션과 플레이어 조합으로 중복될 수 없다.
- 예약은 대기 상태에서만 등록 상태로 변경할 수 있다.
- 취소된 예약은 다시 등록할 수 없다.
- 싯아웃 상태의 게임 엔트리는 리바이를 추가할 수 없다.

## 구조

```text
api
├── domain
└── infrastructure
    └── domain
```

## 빌드 및 테스트

```bash
./gradlew build
./gradlew test
```

Java 21과, 내부 `eunoia` 의존성을 받기 위한 `GITHUB_ACTOR`·`GITHUB_TOKEN`이 필요하다.

## 로컬 실행

기본 설정(`application.yaml`)은 운영 DB를 가리킨다. 로컬에서는 반드시 `local` 프로필을 쓴다.

```bash
# 빈 MySQL에 schema/texhol_ddl.sql을 적용한 뒤
TEXHOL_DB_USERNAME=root TEXHOL_DB_PASSWORD=... \
TEXHOL_BOOTSTRAP_STORE_ID=1 TEXHOL_BOOTSTRAP_LOGIN_ID=owner1 TEXHOL_BOOTSTRAP_PASSWORD=... \
./gradlew :api:bootRun --args='--spring.profiles.active=local'
```

`local` 프로필은 AWS를 부르지 않고, GraphiQL과 introspection을 켜고, 세션 쿠키의 `Secure`를 끈다.

## 계정

스태프 로그인은 HttpOnly 세션 쿠키를 쓴다. 매장의 첫 점장은 `TEXHOL_BOOTSTRAP_STORE_ID`,
`TEXHOL_BOOTSTRAP_LOGIN_ID`, `TEXHOL_BOOTSTRAP_PASSWORD`를 넣고 기동하면 만들어진다.
그 매장에 점장이 이미 있으면 아무것도 하지 않으므로, 만든 뒤에는 환경 변수를 지운다.
값이 잘못됐으면(없는 매장, 이미 쓰는 아이디 등) 서버는 기동하고 `Owner bootstrap failed` 로그만 남긴다.

## DB 마이그레이션

이미 `texhol_ddl.sql`을 적용한 DB는 `schema/migrations/`의 파일을 번호순으로 **배포 전에** 적용한다.
`ddl-auto=validate`라서 빠지면 기동하지 않는다. 새 DB는 `texhol_ddl.sql`만 적용한다.

## 배포

`api` 모듈을 Jib으로 컨테이너 이미지로 빌드한다. 설정은 `gradle.properties`에 있다.

## 라이선스

[LICENSE](LICENSE)
