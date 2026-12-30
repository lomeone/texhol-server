-- V2_04: 정정·삭제·취소 이력
-- V2_03 다음에, 배포 전에 적용한다.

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
