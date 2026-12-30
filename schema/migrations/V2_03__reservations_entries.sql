-- V2_03: 예약 접수 번호, 참가와 예약의 연결, 결제 금액, 손님을 매장별로, 닉네임 비교 규칙
-- V2_02 다음에, 배포 전에 적용한다. 적용 중에는 서버를 내려 둔다. MySQL 8.0 이상이 필요하다.

-- 적용 전에 DB를 백업한다. MySQL의 DDL은 중간에 실패해도 되돌릴 수 없고, 이 파일은 행을 지우고 도착 시간 원문을 덮어쓴다.
-- 지워질 손님(어느 게임의 예약·참가 기록도 없는 행) 확인:
--   SELECT p.player_id, p.nickname FROM players p
--   WHERE NOT EXISTS (SELECT 1 FROM reservations r JOIN game_sessions s ON s.game_session_id = r.game_session_id WHERE r.player_id = p.player_id)
--     AND NOT EXISTS (SELECT 1 FROM game_entries e JOIN game_sessions s ON s.game_session_id = e.game_session_id WHERE e.player_id = p.player_id);
--
-- [기존 데이터가 있으면 먼저 확인] 아래가 한 건이라도 나오면 마지막 유니크 키 추가가 실패하므로 먼저 정리한다.
--   SELECT GROUP_CONCAT(player_id), COUNT(*) FROM players
--   GROUP BY nickname COLLATE utf8mb4_0900_as_ci HAVING COUNT(*) > 1;
-- 해석할 수 없어 '현장'(NULL)이 되는 도착 시간을 남겨 두려면 미리 확인한다.
--   SELECT reservation_id, time FROM reservations
--   WHERE time <> '현장' AND time NOT REGEXP '^([01]?[0-9]|2[0-3]):?[0-5][0-9]$';

-- utf8mb4_unicode_ci는 서로 다른 이모지를 같은 값으로 본다. as_ci는 대소문자는 지금처럼 무시하고 악센트는 구분한다.
ALTER TABLE players
    DROP INDEX idx_players_nickname_u1,
    MODIFY COLUMN nickname VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL COMMENT '닉네임',
    ADD COLUMN store_id BIGINT NULL COMMENT '매장 ID' AFTER player_id;

-- 손님을 매장별로 나눈다. 기록이 있는 매장 중 하나를 원래 행에 주고, 나머지 매장은 행을 복사해 옮긴다.
UPDATE players p
    JOIN (SELECT u.player_id, MIN(s.store_id) AS store_id
          FROM (SELECT player_id, game_session_id FROM reservations
                UNION SELECT player_id, game_session_id FROM game_entries) u
                   JOIN game_sessions s ON s.game_session_id = u.game_session_id
          GROUP BY u.player_id) x ON x.player_id = p.player_id
SET p.store_id = x.store_id,
    p.updated_at = p.updated_at;

INSERT INTO players (store_id, nickname, created_at, updated_at)
SELECT DISTINCT s.store_id, p.nickname, p.created_at, p.updated_at
FROM (SELECT player_id, game_session_id FROM reservations
      UNION SELECT player_id, game_session_id FROM game_entries) u
         JOIN game_sessions s ON s.game_session_id = u.game_session_id
         JOIN players p ON p.player_id = u.player_id
WHERE s.store_id <> p.store_id;

UPDATE reservations r
    JOIN game_sessions s ON s.game_session_id = r.game_session_id
    JOIN players o ON o.player_id = r.player_id
    JOIN players n ON n.store_id = s.store_id AND n.nickname = o.nickname
SET r.player_id = n.player_id,
    r.updated_at = r.updated_at
WHERE o.store_id <> s.store_id;

UPDATE game_entries e
    JOIN game_sessions s ON s.game_session_id = e.game_session_id
    JOIN players o ON o.player_id = e.player_id
    JOIN players n ON n.store_id = s.store_id AND n.nickname = o.nickname
SET e.player_id = n.player_id,
    e.updated_at = e.updated_at
WHERE o.store_id <> s.store_id;

-- 어느 매장에도 예약·참가 기록이 없는 손님(닉네임만 있는 행)은 지운다.
DELETE FROM players WHERE store_id IS NULL;

ALTER TABLE players
    MODIFY COLUMN store_id BIGINT NOT NULL COMMENT '매장 ID',
    ADD UNIQUE KEY idx_players_store_id_nickname_u1 (store_id, nickname);

ALTER TABLE reservations
    ADD COLUMN reservation_number INT NULL COMMENT '접수 번호' AFTER game_session_id,
    MODIFY COLUMN time VARCHAR(50) NULL COMMENT '도착 예정 시각 HH:mm (NULL 현장)';

-- 기존 예약은 게임마다 만든 순서로 번호를 매긴다. 도착 시간은 HH:mm으로 맞추고 현장이나 해석할 수 없는 값은 NULL.
UPDATE reservations r
    JOIN (SELECT reservation_id,
                 ROW_NUMBER() OVER (PARTITION BY game_session_id ORDER BY reservation_id) AS n
          FROM reservations) x ON x.reservation_id = r.reservation_id
SET r.reservation_number = x.n,
    r.time = CASE
                 WHEN r.time REGEXP '^([01]?[0-9]|2[0-3]):?[0-5][0-9]$'
                     THEN CONCAT(LPAD(LEFT(REPLACE(r.time, ':', ''), CHAR_LENGTH(REPLACE(r.time, ':', '')) - 2), 2, '0'),
                                 ':', RIGHT(r.time, 2))
             END,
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
