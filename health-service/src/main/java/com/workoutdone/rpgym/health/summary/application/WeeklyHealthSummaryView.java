package com.workoutdone.rpgym.health.summary.application;

import java.time.LocalDate;
import java.util.List;

/** 기간 내 모든 날짜를 오래된 날부터 담는다. 기록이 없는 날도 빈 항목으로 들어간다. */
public record WeeklyHealthSummaryView(
        LocalDate from,
        LocalDate to,
        List<HealthSummaryView> days
) {
    /** 전체 목표를 달성한 날의 수. */
    public int achievedDays() {
        return (int) days.stream().filter(HealthSummaryView::allGoalsAchieved).count();
    }
}
