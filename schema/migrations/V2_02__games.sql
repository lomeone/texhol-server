-- V2_02: 게임 종류 설정, 영업일, 게임별 시작 시간, 중복 요청 기록
-- V2_01 다음에, 배포 전에 적용한다. 적용 중에는 서버를 내려 둔다(기존 서버는 새 NOT NULL 컬럼을 채우지 않는다).

ALTER TABLE games
    ADD COLUMN start_time TIME NOT NULL DEFAULT '19:00:00' COMMENT '기본 시작 시간' AFTER day_of_week,
    ADD COLUMN buy_in_amount INT NOT NULL DEFAULT 0 COMMENT '바인 기본 금액(원)' AFTER start_time,
    ADD COLUMN rebuy_amount INT NOT NULL DEFAULT 0 COMMENT '리바이 기본 금액(원)' AFTER buy_in_amount,
    ADD COLUMN rebuy_limit INT NULL COMMENT '리바이 한도(NULL 무제한)' AFTER rebuy_amount,
    ADD COLUMN min_players INT NULL COMMENT '최소 인원' AFTER rebuy_limit,
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE COMMENT '사용 여부' AFTER min_players,
    MODIFY COLUMN description VARCHAR(1000) NULL COMMENT '봇 안내문';

ALTER TABLE game_sessions
    ADD COLUMN business_date DATE NULL COMMENT '영업일' AFTER session,
    ADD COLUMN start_time TIME NULL COMMENT '이 게임의 시작 시간' AFTER business_date;

-- 기존 행: 영업일은 생성 시각에서 6시간을 뺀 날짜, 시작 시간은 게임 종류의 값.
-- created_at이 UTC로 저장돼 있었다면 날짜가 다를 수 있으니 기존 데이터가 있으면 확인한다.
UPDATE game_sessions s JOIN games g ON g.game_id = s.game_id
SET s.business_date = DATE(s.created_at - INTERVAL 6 HOUR),
    s.start_time = g.start_time;

ALTER TABLE game_sessions
    MODIFY COLUMN business_date DATE NOT NULL COMMENT '영업일',
    MODIFY COLUMN start_time TIME NOT NULL COMMENT '이 게임의 시작 시간',
    DROP INDEX idx_game_sessions_store_id_game_id_session_u1,
    DROP INDEX idx_game_sessions_store_id_status,
    DROP INDEX idx_game_sessions_game_id,
    ADD UNIQUE KEY idx_game_sessions_game_id_business_date_session_u1 (game_id, business_date, session),
    ADD KEY idx_game_sessions_store_id_business_date (store_id, business_date);

CREATE TABLE idempotency_keys (
    idempotency_key_id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID',
    request_key VARCHAR(64) NOT NULL COMMENT 'clientRequestId',
    operation VARCHAR(50) NOT NULL COMMENT '연산 이름',
    request_hash VARCHAR(64) NOT NULL COMMENT '입력 SHA-256',
    result TEXT NOT NULL COMMENT '처리 결과',
    created_at DATETIME(6) NOT NULL COMMENT '처리일시',

    PRIMARY KEY (idempotency_key_id),
    UNIQUE KEY idx_idempotency_keys_store_id_request_key_u1 (store_id, request_key),
    KEY idx_idempotency_keys_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='중복 요청 방지';
