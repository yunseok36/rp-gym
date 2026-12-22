package com.workoutdone.rpgym.health.summary.adapter.in.web.dto;

import com.workoutdone.rpgym.health.summary.application.HealthSummaryView;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 목표 달성률 응답. 동기화 기록이 없으면 lastSyncedAt은 null, metrics는 빈 배열이다.
 *
 * <p>allGoalsAchieved는 "그날 전체 목표를 달성한 적이 있다"는 뜻이다. 달성 후 누적값이 줄면
 * true인데도 지표별 isAchieved는 false일 수 있다. (docs/health-summary.md)
 */
public record HealthSummaryResponse(
        LocalDate activityDate,
        Instant lastSyncedAt,
        boolean allGoalsAchieved,
        List<Metric> metrics
) {
    public record Metric(
            String type,
            int target,
            int achieved,
            int shortage,
            String unit,
            int rate,
            boolean isAchieved
    ) {
        private static Metric from(HealthSummaryView.Metric metric) {
            return new Metric(
                    metric.type().name(),
                    metric.target().intValue(),
                    metric.achieved().intValue(),
                    metric.shortage().intValue(),
                    metric.unit(),
                    metric.rate(),
                    metric.isAchieved()
            );
        }
    }

    public static HealthSummaryResponse from(HealthSummaryView view) {
        return new HealthSummaryResponse(
                view.activityDate(),
                view.lastSyncedAt(),
                view.allGoalsAchieved(),
                view.metrics().stream().map(Metric::from).toList()
        );
    }
}
