package com.workoutdone.rpgym.health.activity.application;

/** 그날의 첫 동기화 때 하루 요약에 고정할 목표. */
public record DailyGoals(int steps, int activeMinutes, int activeCalories) {
}
