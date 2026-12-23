package com.workoutdone.rpgym.health.workout.application;

import com.workoutdone.rpgym.health.workout.domain.WorkoutType;

import java.util.UUID;

public record RegisterWorkoutCommand(
        UUID userId,
        UUID workoutId,
        WorkoutType type,
        int activeMinutes,
        int steps,
        int activeCalories
) {
}
