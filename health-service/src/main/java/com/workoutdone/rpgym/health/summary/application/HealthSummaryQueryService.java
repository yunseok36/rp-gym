package com.workoutdone.rpgym.health.summary.application;

import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgress;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgressRepository;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummary;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HealthSummaryQueryService implements HealthSummaryQueryUseCase {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int WEEK_DAYS = 7;

    private final DailyHealthSummaryRepository summaryRepository;
    private final DailyGoalProgressRepository progressRepository;
    private final Clock clock;

    /** 오늘(KST)의 목표 달성률. 동기화 기록이 없으면 빈 결과로 응답한다. */
    @Override
    @Transactional(readOnly = true)
    public HealthSummaryView getToday(UUID userId) {
        LocalDate today = today();

        return summaryRepository.findByUserIdAndActivityDate(userId, today)
                .map(summary -> HealthSummaryView.of(
                        summary, progressRepository.findBySummaryId(summary.getSummaryId())))
                .orElseGet(() -> HealthSummaryView.empty(today));
    }

    /**
     * 오늘(KST)을 포함한 최근 7일의 목표 달성률. 기록이 없는 날은 빈 결과로 채운다.
     * 날짜마다 조회하지 않고 요약과 지표를 기간으로 한 번씩만 조회한다.
     */
    @Override
    @Transactional(readOnly = true)
    public WeeklyHealthSummaryView getWeekly(UUID userId) {
        LocalDate to = today();
        LocalDate from = to.minusDays(WEEK_DAYS - 1);

        Map<LocalDate, DailyHealthSummary> summaries = summaryRepository
                .findByUserIdAndActivityDateBetween(userId, from, to).stream()
                .collect(Collectors.toMap(DailyHealthSummary::getActivityDate, Function.identity()));
        Map<UUID, List<DailyGoalProgress>> progresses = progressRepository
                .findByUserIdAndActivityDateBetween(userId, from, to).stream()
                .collect(Collectors.groupingBy(DailyGoalProgress::getSummaryId));

        List<HealthSummaryView> days = from.datesUntil(to.plusDays(1))
                .map(date -> {
                    DailyHealthSummary summary = summaries.get(date);
                    return summary == null
                            ? HealthSummaryView.empty(date)
                            : HealthSummaryView.of(
                                    summary, progresses.getOrDefault(summary.getSummaryId(), List.of()));
                })
                .toList();
        return new WeeklyHealthSummaryView(from, to, days);
    }

    private LocalDate today() {
        return clock.instant().atZone(KST).toLocalDate();
    }
}
