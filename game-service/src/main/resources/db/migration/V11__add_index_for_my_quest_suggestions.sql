-- 내 대기 중인 제안 목록 조회용. 만료된 제안도 PENDING으로 남으므로 expires_at까지 넣어 걸러 낸다.
CREATE INDEX idx_quest_suggestions_user_status
    ON game_service.quest_suggestions (user_id, status, expires_at);
