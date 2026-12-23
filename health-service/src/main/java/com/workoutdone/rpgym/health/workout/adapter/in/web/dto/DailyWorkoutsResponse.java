package com.workoutdone.rpgym.health.workout.adapter.in.web.dto;

import com.workoutdone.rpgym.health.workout.application.DailyWorkoutsView;

import java.time.LocalDate;
import java.util.List;

public record DailyWorkoutsResponse(LocalDate activityDate, List<WorkoutResponse> workouts) {

    public static DailyWorkoutsResponse from(DailyWorkoutsView view) {
        return new DailyWorkoutsResponse(view.activityDate(),
                view.workouts().stream().map(WorkoutResponse::from).toList());
    }
}
