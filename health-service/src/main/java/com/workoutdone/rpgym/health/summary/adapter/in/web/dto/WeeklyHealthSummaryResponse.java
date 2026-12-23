package com.workoutdone.rpgym.health.summary.adapter.in.web.dto;

import com.workoutdone.rpgym.health.summary.application.WeeklyHealthSummaryView;

import java.time.LocalDate;
import java.util.List;

/** 최근 7일 달성률 응답. days는 항상 7개이고, 각 항목은 오늘 조회 응답과 모양이 같다. */
public record WeeklyHealthSummaryResponse(
        LocalDate from,
        LocalDate to,
        int achievedDays,
        List<HealthSummaryResponse> days
) {
    public static WeeklyHealthSummaryResponse from(WeeklyHealthSummaryView view) {
        return new WeeklyHealthSummaryResponse(
                view.from(),
                view.to(),
                view.achievedDays(),
                view.days().stream().map(HealthSummaryResponse::from).toList()
        );
    }
}
