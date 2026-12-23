-- 사용자가 직접 입력한 운동. 하루 합계가 health_activities의 누적 스냅샷이 된다.
CREATE TABLE health_service.workouts (
    workout_id       UUID PRIMARY KEY,
    user_id          UUID NOT NULL,
    activity_date    DATE NOT NULL,
    workout_type     VARCHAR(20) NOT NULL,
    active_minutes   INTEGER NOT NULL,
    steps            INTEGER NOT NULL,
    active_calories  INTEGER NOT NULL,
    version          BIGINT NOT NULL DEFAULT 0,
    created_at       TIMESTAMP NOT NULL DEFAULT now(),
    updated_at       TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX ix_workouts_user_date
    ON health_service.workouts (user_id, activity_date, created_at);
