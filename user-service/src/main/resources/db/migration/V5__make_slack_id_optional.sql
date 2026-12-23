-- Slack을 쓰지 않는 사용자도 가입할 수 있게 한다.
ALTER TABLE user_service.users
    ALTER COLUMN slack_id DROP NOT NULL;
