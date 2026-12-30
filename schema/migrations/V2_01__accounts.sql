-- V2_01: 스태프·점장 계정, 로그인 세션, 로그인 실패 횟수
-- 새 테이블만 만든다. 기존 데이터는 바뀌지 않는다. 배포 전에 적용한다(ddl-auto=validate).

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
