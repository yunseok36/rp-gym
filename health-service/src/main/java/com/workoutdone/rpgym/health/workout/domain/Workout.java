package com.workoutdone.rpgym.health.workout.domain;

import com.workoutdone.rpgym.common.entity.BaseCreatedUpdatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

/** 사용자가 직접 입력한 운동 한 건. 누적값이 아니라 그 운동만의 값이다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "workouts", schema = "health_service")
public class Workout extends BaseCreatedUpdatedEntity {

    /** 클라이언트가 만든 ID. 같은 요청이 두 번 와도 한 건만 저장하는 기준이다. */
    @Id
    @Column(name = "workout_id", nullable = false, updatable = false)
    private UUID workoutId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "activity_date", nullable = false, updatable = false)
    private LocalDate activityDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "workout_type", length = 20, nullable = false)
    private WorkoutType type;

    @Column(name = "active_minutes", nullable = false)
    private int activeMinutes;

    @Column(name = "steps", nullable = false)
    private int steps;

    @Column(name = "active_calories", nullable = false)
    private int activeCalories;

    /** ID를 직접 넣으므로, null이어야 Spring Data가 새 엔티티로 보고 INSERT한다. 직접 대입하지 않는다. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public static Workout create(UUID workoutId, UUID userId, LocalDate activityDate, WorkoutType type,
                                 int activeMinutes, int steps, int activeCalories) {
        Workout workout = new Workout();
        workout.workoutId = workoutId;
        workout.userId = userId;
        workout.activityDate = activityDate;
        workout.type = type;
        workout.activeMinutes = activeMinutes;
        workout.steps = steps;
        workout.activeCalories = activeCalories;
        return workout;
    }

    /** 값이 실제로 바뀌었으면 true. */
    public boolean change(WorkoutType type, int activeMinutes, int steps, int activeCalories) {
        if (this.type == type && this.activeMinutes == activeMinutes
                && this.steps == steps && this.activeCalories == activeCalories) {
            return false;
        }
        this.type = type;
        this.activeMinutes = activeMinutes;
        this.steps = steps;
        this.activeCalories = activeCalories;
        return true;
    }

    public boolean isOwnedBy(UUID userId) {
        return this.userId.equals(userId);
    }
}
