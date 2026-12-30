# Entity Diagram

> `Player`·`GameSession`·`Reservation`·`BuyInRecord`의 필드·제약·상태 전이는 v2 기준이다. 그 밖에 코드와 다른 부분이 있으면 `docs/v2/`와 `schema/texhol_ddl.sql`이 우선한다.

## Texhol — 홀덤 매장 운영

```mermaid
erDiagram
    Store {
        Long    store_id    PK
        String  name        "UK NOT NULL"
        String  location    "NOT NULL"
        String  address     "nullable"
        String  imageUrl    "NOT NULL"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    Player {
        Long    player_id   PK
        Long    store_id    FK
        String  nickname    "NOT NULL"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    Game {
        Long    game_id     PK
        Long    store_id    FK
        String  gameType    "NOT NULL"
        Int     session     "NOT NULL"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    GameType {
        Long    game_type_id    PK
        Long    store_id        FK
        String  name            "NOT NULL"
        String  scheduleType    "DAILY|WEEKLY|MONTHLY|CUSTOM"
        Int     dayOfWeek       "nullable  0-6  WEEKLY 전용"
        String  description     "nullable"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    GameSession {
        Long    game_session_id PK
        Long    store_id        FK
        Long    game_type_id    FK
        Int     session         "NOT NULL  부"
        LocalDate businessDate  "NOT NULL  06:00 기준"
        LocalTime startTime     "NOT NULL"
        String  status          "RECRUITING|EARLY_CLOSE|CLOSED"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    GameEntry {
        Long    game_entry_id   PK
        Long    game_session_id FK
        Long    player_id       FK
        String  status          "ALIVE|SIT_OUT"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    BuyInRecord {
        Long    buy_in_id       PK
        Int     amount          "원"
        Long    game_entry_id   FK
        String  type            "INITIAL|RE_BUY"
        String  paymentMethod   "CASH|CARD|POINTS"
        LocalDateTime createdAt
    }

    Reservation {
        Long    reservation_id  PK
        Long    game_session_id FK
        Long    player_id       FK
        String  time            "HH:mm  nullable(현장)"
        String  status          "WAITING|REGISTERED|CANCELLED"
        LocalDateTime createdAt
        LocalDateTime updatedAt
    }

    Store        ||--o{ Game        : "보유"
    Store        ||--o{ GameType    : "정의"
    Store        ||--o{ GameSession : "개최"
    GameType     ||--o{ GameSession : "스케줄"
    GameSession  ||--o{ GameEntry   : "참여자"
    GameSession  ||--o{ Reservation : "예약"
    Player       ||--o{ GameEntry   : "참가"
    Player       ||--o{ Reservation : "예약"
    GameEntry    ||--o{ BuyInRecord : "바이인 기록"
```

---

## 상태 머신 (State Machines)

```mermaid
stateDiagram-v2
    direction LR

    state "GameSession" as GS {
        [*] --> RECRUITING
        RECRUITING --> EARLY_CLOSE : 예약 마감
        RECRUITING --> CLOSED      : 종료
        EARLY_CLOSE --> RECRUITING : 접수 재개
        EARLY_CLOSE --> CLOSED     : 종료
        CLOSED --> EARLY_CLOSE     : 재개(점장)
    }
```

```mermaid
stateDiagram-v2
    direction LR

    state "Reservation" as R {
        [*] --> WAITING
        WAITING    --> REGISTERED : register()
        WAITING    --> CANCELLED  : cancel()
        REGISTERED --> WAITING    : restore() 참가 취소
    }
```

```mermaid
stateDiagram-v2
    direction LR

    state "GameEntry" as GE {
        [*] --> ALIVE
        ALIVE   --> SIT_OUT : sitOut()
        SIT_OUT --> ALIVE   : returnToGame()
    }
```

---

## 전체 구조 요약

```mermaid
graph TD
    subgraph Texhol["🎰 Texhol — 홀덤 매장 운영"]
        Store["Store\n매장"]
        Player["Player\n플레이어"]
        Game["Game\n게임 메타"]
        GameType["GameType\n게임 유형"]
        GameSession["GameSession\n게임 세션"]
        GameEntry["GameEntry\n참여 엔트리"]
        BuyInRecord["BuyInRecord\n바이인 기록"]
        Reservation["Reservation\n사전 예약"]

        Store --> Game
        Store --> GameType
        Store --> GameSession
        GameType --> GameSession
        GameSession --> GameEntry
        GameSession --> Reservation
        Player --> GameEntry
        Player --> Reservation
        GameEntry --> BuyInRecord
    end

    subgraph Common["🔧 공통 인프라"]
        AuditEntity["AuditEntity\ncreatedAt / updatedAt\n@MappedSuperclass"]
    end

    Texhol -. "extends" .-> AuditEntity
```

---

## 유니크 제약 (Unique Constraints)

| 테이블 | 유니크 키 | 설명 |
|---|---|---|
| `stores` | `name` | 매장명 중복 불가 |
| `players` | `(store_id, nickname)` | 매장 안에서 닉네임 중복 불가 |
| `games` | `(store_id, game_type, session)` | 매장·유형·회차 조합 |
| `game_types` | `(store_id, name)` | 매장 내 게임 유형명 |
| `game_sessions` | `(game_id, business_date, session)` | 영업일·게임 종류 안의 부 |
| `game_entries` | `(game_session_id, player_id)` | 세션 내 플레이어 중복 참가 불가 |
| `reservations` | `(game_session_id, reservation_number)` | 게임 안의 접수 번호. 대기 중복은 서버가 막는다 |

## 인덱스 (Indexes)

| 테이블 | 인덱스 컬럼 | 목적 |
|---|---|---|
| `game_sessions` | `(store_id, business_date)` | 매장의 영업일 게임 조회 |
| `game_entries` | `player_id` | 플레이어별 참가 이력 조회 |
| `reservations` | `player_id` | 플레이어별 예약 조회 |
