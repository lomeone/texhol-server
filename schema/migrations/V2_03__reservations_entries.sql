-- V2_03: 예약 접수 번호, 참가와 예약의 연결, 결제 금액, 닉네임 비교 규칙
-- V2_02 다음에, 배포 전에 적용한다. 적용 중에는 서버를 내려 둔다. MySQL 8.0 이상이 필요하다.

-- utf8mb4_unicode_ci는 서로 다른 이모지를 같은 값으로 본다. 대소문자를 구분하지 않는 것은 그대로다.
ALTER TABLE players
    MODIFY COLUMN nickname VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '닉네임';

ALTER TABLE reservations
    ADD COLUMN reservation_number INT NULL COMMENT '접수 번호' AFTER game_session_id,
    MODIFY COLUMN time VARCHAR(50) NULL COMMENT '도착 예정 시각 HH:mm (NULL 현장)';

-- 기존 예약은 게임마다 만든 순서로 번호를 매긴다.
UPDATE reservations r
    JOIN (SELECT reservation_id,
                 ROW_NUMBER() OVER (PARTITION BY game_session_id ORDER BY reservation_id) AS n
          FROM reservations) x ON x.reservation_id = r.reservation_id
SET r.reservation_number = x.n,
    r.time = NULLIF(r.time, '현장'),
    r.updated_at = r.updated_at;

-- 취소한 닉네임을 다시 예약할 수 있어야 해서 (게임, 플레이어) 유니크를 없앤다. 대기 중복은 서버가 막는다.
ALTER TABLE reservations
    MODIFY COLUMN reservation_number INT NOT NULL COMMENT '접수 번호',
    ADD UNIQUE KEY idx_reservations_game_session_id_reservation_number_u1 (game_session_id, reservation_number),
    DROP INDEX idx_reservations_game_session_id_player_id_u1;

ALTER TABLE game_entries
    ADD COLUMN reservation_id BIGINT NULL COMMENT '예약에서 온 참가면 그 예약' AFTER player_id;

UPDATE game_entries e
    JOIN reservations r ON r.game_session_id = e.game_session_id AND r.player_id = e.player_id
        AND r.status = 'REGISTERED'
SET e.reservation_id = r.reservation_id,
    e.updated_at = e.updated_at;

-- 기존 결제 기록의 금액은 알 수 없어 0원이다.
ALTER TABLE buy_in_records
    ADD COLUMN buy_in_id BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID (PK)' FIRST,
    ADD COLUMN amount INT NOT NULL DEFAULT 0 COMMENT '금액(원)' AFTER payment_method,
    ADD PRIMARY KEY (buy_in_id);
