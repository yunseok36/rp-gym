package com.workoutdone.rpgym.health.workout.application;

/** created가 false면 같은 ID로 이미 저장된 운동이다. */
public record RegisterWorkoutResult(WorkoutView workout, boolean created) {
}
