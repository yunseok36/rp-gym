package com.workoutdone.rpgym.health.workout.application;

import java.time.LocalDate;
import java.util.List;

public record DailyWorkoutsView(LocalDate activityDate, List<WorkoutView> workouts) {
}
