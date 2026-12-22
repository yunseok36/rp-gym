package com.workoutdone.rpgym.health.summary.application;

import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgressRepository;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class HealthSummaryQueryService implements HealthSummaryQueryUseCase {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final DailyHealthSummaryRepository summaryRepository;
    private final DailyGoalProgressRepository progressRepository;
    private final Clock clock;

    /** 오늘(KST)의 목표 달성률. 동기화 기록이 없으면 빈 결과로 응답한다. */
    @Override
    @Transactional(readOnly = true)
    public HealthSummaryView getToday(UUID userId) {
        LocalDate today = clock.instant().atZone(KST).toLocalDate();

        return summaryRepository.findByUserIdAndActivityDate(userId, today)
                .map(summary -> HealthSummaryView.of(
                        summary, progressRepository.findBySummaryId(summary.getSummaryId())))
                .orElseGet(() -> HealthSummaryView.empty(today));
    }
}
