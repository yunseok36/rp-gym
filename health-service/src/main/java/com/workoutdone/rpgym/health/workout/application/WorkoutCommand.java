package com.workoutdone.rpgym.health.workout.application;

import com.workoutdone.rpgym.health.workout.domain.WorkoutType;

import java.util.UUID;

/** 운동 한 건의 입력과 수정에 함께 쓴다. */
public record WorkoutCommand(
        UUID userId,
        UUID workoutId,
        WorkoutType type,
        int activeMinutes,
        int steps,
        int activeCalories
) {
}
