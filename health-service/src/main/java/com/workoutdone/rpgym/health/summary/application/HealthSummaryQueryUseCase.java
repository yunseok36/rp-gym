package com.workoutdone.rpgym.health.summary.application;

import java.util.UUID;

public interface HealthSummaryQueryUseCase {

    HealthSummaryView getToday(UUID userId);

    WeeklyHealthSummaryView getWeekly(UUID userId);
}
