package com.workoutdone.rpgym.health.summary.application;

import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgress;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummary;
import com.workoutdone.rpgym.health.summary.domain.MetricType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record HealthSummaryView(
        LocalDate activityDate,
        Instant lastSyncedAt,
        boolean allGoalsAchieved,
        List<Metric> metrics
) {
    public record Metric(
            MetricType type,
            BigDecimal target,
            BigDecimal achieved,
            BigDecimal shortage,
            String unit,
            int rate,
            boolean isAchieved
    ) {
        private static Metric of(DailyGoalProgress progress) {
            return new Metric(
                    progress.getMetricType(),
                    progress.getTargetValue(),
                    progress.getAchievedValue(),
                    progress.getShortageValue(),
                    progress.getUnit(),
                    progress.getAchievementRate(),
                    progress.isAchieved()
            );
        }
    }

    /** DB 조회 순서는 보장되지 않으므로 MetricType 선언 순서로 정렬한다. */
    public static HealthSummaryView of(DailyHealthSummary summary, List<DailyGoalProgress> progresses) {
        return new HealthSummaryView(
                summary.getActivityDate(),
                summary.getLastSyncedAt(),
                summary.isAllGoalsAchieved(),
                progresses.stream()
                        .sorted(Comparator.comparing(DailyGoalProgress::getMetricType))
                        .map(Metric::of)
                        .toList()
        );
    }

    /** 아직 동기화 기록이 없는 날. 목표는 첫 동기화 때 정해지므로 지표를 비워 둔다. */
    public static HealthSummaryView empty(LocalDate activityDate) {
        return new HealthSummaryView(activityDate, null, false, List.of());
    }
}
