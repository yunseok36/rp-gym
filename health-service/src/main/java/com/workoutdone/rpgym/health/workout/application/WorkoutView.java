package com.workoutdone.rpgym.health.workout.application;

import com.workoutdone.rpgym.health.workout.domain.Workout;
import com.workoutdone.rpgym.health.workout.domain.WorkoutType;

import java.time.LocalDate;
import java.util.UUID;

public record WorkoutView(
        UUID workoutId,
        LocalDate activityDate,
        WorkoutType type,
        int activeMinutes,
        int steps,
        int activeCalories
) {
    public static WorkoutView of(Workout workout) {
        return new WorkoutView(workout.getWorkoutId(), workout.getActivityDate(), workout.getType(),
                workout.getActiveMinutes(), workout.getSteps(), workout.getActiveCalories());
    }
}
