-- ============================================================================
-- Texhol Database DDL (MySQL)
-- ============================================================================
-- Generated from texhol-server domain entities
--
-- Execution Order:
-- 1. stores
-- 2. players
-- 3. games
-- 4. game_sessions
-- 5. reservations
-- 6. game_entries
-- 7. buy_in_records
--
-- ============================================================================

-- Drop tables in reverse order (to handle foreign key constraints)
DROP TABLE IF EXISTS account_sessions;
DROP TABLE IF EXISTS accounts;
DROP TABLE IF EXISTS login_attempts;
DROP TABLE IF EXISTS correction_logs;
DROP TABLE IF EXISTS idempotency_keys;
DROP TABLE IF EXISTS buy_in_records;
DROP TABLE IF EXISTS game_entries;
DROP TABLE IF EXISTS reservations;
DROP TABLE IF EXISTS game_sessions;
DROP TABLE IF EXISTS games;
DROP TABLE IF EXISTS players;
DROP TABLE IF EXISTS stores;

-- ============================================================================
-- Table: stores
-- Description: 매장 정보
-- ============================================================================
CREATE TABLE stores (
    store_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '매장 ID (PK)',
    name VARCHAR(255) NOT NULL COMMENT '매장명',
    location VARCHAR(32) NOT NULL COMMENT '위치 (시/구)',
    address VARCHAR(128) NULL COMMENT '상세 주소',
    image_url VARCHAR(255) NOT NULL COMMENT '이미지 URL',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (store_id),
    UNIQUE KEY idx_stores_name_u1 (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='매장';

-- ============================================================================
-- Table: players
-- Description: 플레이어 정보
-- ============================================================================
CREATE TABLE players (
    player_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '플레이어 ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID',
    nickname VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL COMMENT '닉네임',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (player_id),
    UNIQUE KEY idx_players_store_id_nickname_u1 (store_id, nickname)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='플레이어';

-- ============================================================================
-- Table: games
-- Description: 게임 (데일리, 주간, 월간 등 스케줄 정의)
-- ============================================================================
CREATE TABLE games (
    game_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '게임 ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID (FK)',
    name VARCHAR(100) NOT NULL COMMENT '게임명 (예: 데일리, 몬스터, 메인)',
    schedule_type VARCHAR(20) NOT NULL COMMENT '스케줄 타입 (DAILY, WEEKLY, MONTHLY, CUSTOM)',
    day_of_week INT NULL COMMENT '요일 (0-6, Sunday-Saturday), WEEKLY일 때만 사용',
    start_time TIME NOT NULL DEFAULT '19:00:00' COMMENT '기본 시작 시간',
    buy_in_amount INT NOT NULL DEFAULT 0 COMMENT '바인 기본 금액(원)',
    rebuy_amount INT NOT NULL DEFAULT 0 COMMENT '리바이 기본 금액(원)',
    rebuy_limit INT NULL COMMENT '리바이 한도(NULL 무제한)',
    min_players INT NULL COMMENT '최소 인원',
    active BOOLEAN NOT NULL DEFAULT TRUE COMMENT '사용 여부',
    description VARCHAR(1000) NULL COMMENT '봇 안내문',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (game_id),
    UNIQUE KEY idx_games_store_id_name_u1 (store_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='게임';

-- ============================================================================
-- Table: game_sessions
-- Description: 게임 세션 (실제 진행되는 게임)
-- ============================================================================
CREATE TABLE game_sessions (
    game_session_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '게임 세션 ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID (FK)',
    game_id BIGINT NOT NULL COMMENT '게임 ID (FK)',
    session INT NOT NULL COMMENT '부 (같은 영업일·게임 종류 안의 순번)',
    business_date DATE NOT NULL COMMENT '영업일',
    start_time TIME NOT NULL COMMENT '이 게임의 시작 시간',
    status VARCHAR(20) NOT NULL DEFAULT 'RECRUITING' COMMENT '상태 (RECRUITING, EARLY_CLOSE, CLOSED)',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (game_session_id),
    UNIQUE KEY idx_game_sessions_game_id_business_date_session_u1 (game_id, business_date, session),
    KEY idx_game_sessions_store_id_business_date (store_id, business_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='게임 세션';

-- ============================================================================
-- Table: reservations
-- Description: 예약 정보
-- ============================================================================
CREATE TABLE reservations (
    reservation_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '예약 ID (PK)',
    game_session_id BIGINT NOT NULL COMMENT '게임 세션 ID (FK)',
    reservation_number INT NOT NULL COMMENT '접수 번호',
    player_id BIGINT NOT NULL COMMENT '플레이어 ID (FK)',
    time VARCHAR(50) NULL COMMENT '도착 예정 시각 HH:mm (NULL 현장)',
    status VARCHAR(20) NOT NULL DEFAULT 'WAITING' COMMENT '상태 (WAITING, REGISTERED, CANCELLED)',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (reservation_id),
    UNIQUE KEY idx_reservations_game_session_id_reservation_number_u1 (game_session_id, reservation_number),
    KEY idx_reservations_player_id (player_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='예약';

-- ============================================================================
-- Table: game_entries
-- Description: 게임 참가 엔트리 (실제 게임에 참여한 플레이어)
-- ============================================================================
CREATE TABLE game_entries (
    game_entry_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '게임 엔트리 ID (PK)',
    game_session_id BIGINT NOT NULL COMMENT '게임 세션 ID (FK)',
    player_id BIGINT NOT NULL COMMENT '플레이어 ID (FK)',
    reservation_id BIGINT NULL COMMENT '예약에서 온 참가면 그 예약',
    status VARCHAR(20) NOT NULL DEFAULT 'ALIVE' COMMENT '상태 (ALIVE, SIT_OUT)',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (game_entry_id),
    UNIQUE KEY idx_game_entries_game_session_id_player_id_u1 (game_session_id, player_id),
    KEY idx_game_entries_player_id (player_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='게임 엔트리';

-- ============================================================================
-- Table: buy_in_records
-- Description: 바이인 기록 (초기 바이인 + 리바이)
-- Note: game_entries에 종속. 리바이 삭제와 참가 취소 때 지운다
-- ============================================================================
CREATE TABLE buy_in_records (
    buy_in_id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID (PK)',
    game_entry_id BIGINT NOT NULL COMMENT '게임 엔트리 ID (FK)',
    type VARCHAR(20) NOT NULL COMMENT '타입 (INITIAL, RE_BUY)',
    payment_method VARCHAR(20) NOT NULL COMMENT '결제 수단 (CASH, CARD, POINTS)',
    amount INT NOT NULL DEFAULT 0 COMMENT '금액(원)',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',

    PRIMARY KEY (buy_in_id),
    KEY idx_buy_in_records_game_entry_id (game_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='바이인 기록';

-- ============================================================================
-- Accounts (V2_01)
-- ============================================================================
CREATE TABLE accounts (
    account_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '계정 ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID (FK)',
    login_id VARCHAR(50) NOT NULL COMMENT '로그인 아이디(소문자)',
    name VARCHAR(50) NOT NULL COMMENT '이름',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 해시',
    role VARCHAR(20) NOT NULL COMMENT '역할 (OWNER, STAFF)',
    active BOOLEAN NOT NULL DEFAULT TRUE COMMENT '사용 여부',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (account_id),
    UNIQUE KEY idx_accounts_login_id_u1 (login_id),
    KEY idx_accounts_store_id (store_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='계정';

CREATE TABLE account_sessions (
    account_session_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '세션 ID (PK)',
    account_id BIGINT NOT NULL COMMENT '계정 ID (FK)',
    token_hash VARCHAR(64) NOT NULL COMMENT '토큰 SHA-256',
    expires_at DATETIME(6) NOT NULL COMMENT '만료일시',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',

    PRIMARY KEY (account_session_id),
    UNIQUE KEY idx_account_sessions_token_hash_u1 (token_hash),
    KEY idx_account_sessions_account_id (account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='로그인 세션';

CREATE TABLE login_attempts (
    login_id VARCHAR(50) NOT NULL COMMENT '시도한 아이디 (PK)',
    failed_count INT NOT NULL DEFAULT 0 COMMENT '연속 실패 횟수',
    locked_until DATETIME(6) NULL COMMENT '잠금 해제 일시',
    last_attempted_at DATETIME(6) NOT NULL COMMENT '마지막 시도 일시',

    PRIMARY KEY (login_id),
    KEY idx_login_attempts_last_attempted_at (last_attempted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='로그인 실패 기록';

-- ============================================================================
-- Idempotency keys (V2_02)
-- ============================================================================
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

-- ============================================================================
-- Correction logs (V2_04)
-- ============================================================================
CREATE TABLE correction_logs (
    correction_log_id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID (PK)',
    store_id BIGINT NOT NULL COMMENT '매장 ID',
    account_id BIGINT NOT NULL COMMENT '고친 계정 ID',
    game_session_id BIGINT NOT NULL COMMENT '게임 세션 ID',
    action VARCHAR(30) NOT NULL COMMENT '종류',
    target_id BIGINT NOT NULL COMMENT '대상 ID(결제 기록, 참가, 예약)',
    before_value TEXT NOT NULL COMMENT '변경 전',
    after_value TEXT NULL COMMENT '변경 후(삭제면 NULL)',
    created_at DATETIME(6) NOT NULL COMMENT '처리일시',

    PRIMARY KEY (correction_log_id),
    KEY idx_correction_logs_store_id_created_at (store_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='정정 이력';

-- ============================================================================
-- Sample Data (Optional)
-- ============================================================================

-- Insert sample store
INSERT INTO stores (name, location, address, image_url, created_at, updated_at) VALUES
('파이널나인 샤로수길', '서울시 관악구', '서울시 관악구 샤로수길 123', 'https://picsum.photos/seed/final9-1/600/400', NOW(), NOW()),
('KMGM 이태원', '서울시 용산구', '서울시 용산구 이태원로 456', 'https://picsum.photos/seed/kmgm-1/600/400', NOW(), NOW());

-- Insert sample players
INSERT INTO players (store_id, nickname, created_at, updated_at) VALUES
(1, '김철수', NOW(), NOW()),
(1, '이영희', NOW(), NOW()),
(1, '박지민', NOW(), NOW());

-- Insert sample games
INSERT INTO games (store_id, name, schedule_type, day_of_week, description, created_at, updated_at) VALUES
(1, '데일리', 'DAILY', NULL, '매일 진행', NOW(), NOW()),
(1, '몬스터', 'DAILY', NULL, '매일 진행', NOW(), NOW()),
(1, '메인', 'WEEKLY', 6, '매주 토요일', NOW(), NOW());

-- Insert sample game sessions
INSERT INTO game_sessions (store_id, game_id, session, business_date, start_time, status, created_at, updated_at) VALUES
(1, 1, 1, CURDATE(), '19:00:00', 'RECRUITING', NOW(), NOW()),
(1, 2, 1, CURDATE(), '21:00:00', 'RECRUITING', NOW(), NOW());

-- ============================================================================
-- Verification Queries
-- ============================================================================

-- Show all tables
-- SHOW TABLES;

-- Show table structures
-- DESCRIBE stores;
-- DESCRIBE players;
-- DESCRIBE games;
-- DESCRIBE game_sessions;
-- DESCRIBE reservations;
-- DESCRIBE game_entries;
-- DESCRIBE buy_in_records;

-- Show indexes
-- SHOW INDEX FROM stores;
-- SHOW INDEX FROM game_sessions;
-- SHOW INDEX FROM reservations;
-- SHOW INDEX FROM game_entries;

-- Show foreign keys
-- SELECT
--     TABLE_NAME,
--     COLUMN_NAME,
--     CONSTRAINT_NAME,
--     REFERENCED_TABLE_NAME,
--     REFERENCED_COLUMN_NAME
-- FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
-- WHERE TABLE_SCHEMA = DATABASE()
--     AND REFERENCED_TABLE_NAME IS NOT NULL
-- ORDER BY TABLE_NAME, CONSTRAINT_NAME;
