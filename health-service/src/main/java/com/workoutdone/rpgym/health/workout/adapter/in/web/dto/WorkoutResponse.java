package com.workoutdone.rpgym.health.workout.adapter.in.web.dto;

import com.workoutdone.rpgym.health.workout.application.WorkoutView;

import java.time.LocalDate;
import java.util.UUID;

public record WorkoutResponse(
        UUID workoutId,
        LocalDate activityDate,
        String type,
        int activeMinutes,
        int steps,
        int activeCalories
) {
    public static WorkoutResponse from(WorkoutView view) {
        return new WorkoutResponse(view.workoutId(), view.activityDate(), view.type().name(),
                view.activeMinutes(), view.steps(), view.activeCalories());
    }
}
