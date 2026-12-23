package com.workoutdone.rpgym.health.summary.integration;

import com.workoutdone.rpgym.health.config.JpaAuditingConfig;
import com.workoutdone.rpgym.health.summary.adapter.out.persistence.DailyGoalProgressRepositoryImpl;
import com.workoutdone.rpgym.health.summary.adapter.out.persistence.DailyHealthSummaryRepositoryImpl;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryQueryService;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryView;
import com.workoutdone.rpgym.health.summary.application.WeeklyHealthSummaryView;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgress;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgressRepository;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummary;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import com.workoutdone.rpgym.health.summary.domain.MetricType;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@TestPropertySource(properties = {
        "spring.flyway.schemas=health_service",
        "spring.jpa.properties.hibernate.default_schema=health_service",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Import({JpaAuditingConfig.class, DailyHealthSummaryRepositoryImpl.class, DailyGoalProgressRepositoryImpl.class})
@DisplayName("달성률 조회 (PostgreSQL)")
class HealthSummaryQueryIntegrationTest {

    /** 한국 시각으로 2026-12-22 23:59:59 */
    private static final Instant BEFORE_MIDNIGHT = Instant.parse("2026-12-22T14:59:59Z");
    /** 한국 시각으로 2026-12-23 00:00:00 */
    private static final Instant MIDNIGHT = Instant.parse("2026-12-22T15:00:00Z");
    private static final LocalDate DEC_22 = LocalDate.of(2026, 12, 22);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    DailyHealthSummaryRepository summaryRepository;
    @Autowired
    DailyGoalProgressRepository progressRepository;
    @Autowired
    EntityManager entityManager;

    private final UUID userId = UUID.randomUUID();

    private HealthSummaryView getTodayAt(Instant now, UUID targetUserId) {
        return serviceAt(now).getToday(targetUserId);
    }

    private WeeklyHealthSummaryView getWeeklyAt(Instant now, UUID targetUserId) {
        return serviceAt(now).getWeekly(targetUserId);
    }

    /** 영속성 컨텍스트를 비워 실제 DB에서 읽게 한다. */
    private HealthSummaryQueryService serviceAt(Instant now) {
        entityManager.flush();
        entityManager.clear();
        return new HealthSummaryQueryService(
                summaryRepository, progressRepository, Clock.fixed(now, ZoneOffset.UTC));
    }

    /** 걸음 수만 다른 하루 기록을 저장한다. */
    private DailyHealthSummary savedDay(UUID ownerId, LocalDate date, int steps) {
        DailyHealthSummary summary = DailyHealthSummary.createFor(ownerId, date, BEFORE_MIDNIGHT);
        summary.applySync(steps, 60, 300, BEFORE_MIDNIGHT, BEFORE_MIDNIGHT);
        summary = summaryRepository.save(summary);
        DailyGoalProgress progress = DailyGoalProgress.createFor(
                summary.getSummaryId(), ownerId, date, MetricType.STEPS, BigDecimal.valueOf(5000));
        progress.updateAchieved(BigDecimal.valueOf(steps));
        progressRepository.save(progress);
        return summary;
    }

    private DailyGoalProgress progress(DailyHealthSummary summary, MetricType type, int target, int achieved) {
        DailyGoalProgress progress = DailyGoalProgress.createFor(
                summary.getSummaryId(), userId, DEC_22, type, BigDecimal.valueOf(target));
        progress.updateAchieved(BigDecimal.valueOf(achieved));
        return progress;
    }

    private DailyHealthSummary savedSummary() {
        DailyHealthSummary summary = DailyHealthSummary.createFor(userId, DEC_22, BEFORE_MIDNIGHT);
        summary.applySync(3100, 60, 299, BEFORE_MIDNIGHT, BEFORE_MIDNIGHT);
        summary = summaryRepository.save(summary);
        // 정렬 확인을 위해 일부러 역순으로 저장한다.
        progressRepository.saveAll(List.of(
                progress(summary, MetricType.ACTIVE_CALORIES, 300, 299),
                progress(summary, MetricType.ACTIVE_MINUTES, 60, 60),
                progress(summary, MetricType.STEPS, 5000, 3100)));
        return summary;
    }

    @Test
    @DisplayName("저장된 진행 상황을 지표 순서대로 달성률과 함께 돌려준다")
    void returnsMetricsInOrder() {
        savedSummary();

        HealthSummaryView view = getTodayAt(BEFORE_MIDNIGHT, userId);

        assertThat(view.activityDate()).isEqualTo(DEC_22);
        assertThat(view.lastSyncedAt()).isEqualTo(BEFORE_MIDNIGHT);
        assertThat(view.allGoalsAchieved()).isFalse();
        assertThat(view.metrics()).extracting(HealthSummaryView.Metric::type)
                .containsExactly(MetricType.STEPS, MetricType.ACTIVE_MINUTES, MetricType.ACTIVE_CALORIES);
        assertThat(view.metrics()).extracting(HealthSummaryView.Metric::rate)
                .containsExactly(62, 100, 99);
        assertThat(view.metrics()).extracting(HealthSummaryView.Metric::isAchieved)
                .containsExactly(false, true, false);
    }

    @Test
    @DisplayName("한국 자정이 되면 어제 기록 대신 새 날짜의 빈 결과를 준다")
    void switchesDateAtKoreanMidnight() {
        savedSummary();

        HealthSummaryView view = getTodayAt(MIDNIGHT, userId);

        assertThat(view).isEqualTo(HealthSummaryView.empty(LocalDate.of(2026, 12, 23)));
    }

    @Test
    @DisplayName("다른 사용자의 기록은 보이지 않는다")
    void doesNotExposeOtherUsersSummary() {
        savedSummary();

        HealthSummaryView view = getTodayAt(BEFORE_MIDNIGHT, UUID.randomUUID());

        assertThat(view).isEqualTo(HealthSummaryView.empty(DEC_22));
    }

    @Test
    @DisplayName("전체 달성 후 누적값이 줄면 전체는 달성, 지표는 미달성으로 나온다")
    void keepsAllGoalsAchievedAfterDecrease() {
        savedSummary().markAllGoalsAchieved(BEFORE_MIDNIGHT);

        HealthSummaryView view = getTodayAt(BEFORE_MIDNIGHT, userId);

        assertThat(view.allGoalsAchieved()).isTrue();
        assertThat(view.metrics().get(0).isAchieved()).isFalse();
    }

    @Test
    @DisplayName("주간 — 오늘 포함 7일을 날짜순으로 주고, 기록 없는 날은 비우고, 8일 전은 제외한다")
    void weeklyReturnsSevenDaysInOrder() {
        // 정렬 확인을 위해 일부러 역순으로 저장한다.
        savedDay(userId, DEC_22, 1000);
        savedDay(userId, DEC_22.minusDays(3), 5000).markAllGoalsAchieved(BEFORE_MIDNIGHT);
        savedDay(userId, DEC_22.minusDays(6), 5000).markAllGoalsAchieved(BEFORE_MIDNIGHT);
        savedDay(userId, DEC_22.minusDays(7), 5000).markAllGoalsAchieved(BEFORE_MIDNIGHT);

        WeeklyHealthSummaryView view = getWeeklyAt(BEFORE_MIDNIGHT, userId);

        assertThat(view.from()).isEqualTo(LocalDate.of(2026, 12, 16));
        assertThat(view.to()).isEqualTo(DEC_22);
        assertThat(view.achievedDays()).isEqualTo(2);
        assertThat(view.days()).extracting(HealthSummaryView::activityDate)
                .containsExactlyElementsOf(view.from().datesUntil(DEC_22.plusDays(1)).toList());
        // 각 날짜에 그날의 지표가 붙어야 한다.
        assertThat(view.days().get(0).metrics()).extracting(HealthSummaryView.Metric::rate).containsExactly(100);
        assertThat(view.days().get(3).metrics()).extracting(HealthSummaryView.Metric::rate).containsExactly(100);
        assertThat(view.days().get(6).metrics()).extracting(HealthSummaryView.Metric::rate).containsExactly(20);
        for (int emptyDay : List.of(1, 2, 4, 5)) {
            assertThat(view.days().get(emptyDay))
                    .isEqualTo(HealthSummaryView.empty(view.from().plusDays(emptyDay)));
        }
    }

    @Test
    @DisplayName("주간 — 한국 자정이 되면 기간이 하루 밀린다")
    void weeklyShiftsAtKoreanMidnight() {
        savedDay(userId, DEC_22.minusDays(6), 5000);

        assertThat(getWeeklyAt(BEFORE_MIDNIGHT, userId).days().get(0).metrics()).hasSize(1);

        WeeklyHealthSummaryView afterMidnight = getWeeklyAt(MIDNIGHT, userId);
        assertThat(afterMidnight.from()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(afterMidnight.to()).isEqualTo(LocalDate.of(2026, 12, 23));
        assertThat(afterMidnight.days()).hasSize(7).allMatch(day -> day.metrics().isEmpty());
    }

    @Test
    @DisplayName("주간 — 다른 사용자의 기록은 보이지 않는다")
    void weeklyDoesNotExposeOtherUsers() {
        savedDay(UUID.randomUUID(), DEC_22, 5000).markAllGoalsAchieved(BEFORE_MIDNIGHT);

        WeeklyHealthSummaryView view = getWeeklyAt(BEFORE_MIDNIGHT, userId);

        assertThat(view.achievedDays()).isZero();
        assertThat(view.days()).hasSize(7).allMatch(day -> day.lastSyncedAt() == null && day.metrics().isEmpty());
    }

    @Test
    @DisplayName("주간 — 7일 모두 기록이 있어도 쿼리는 2번만 나간다")
    void weeklyUsesTwoQueries() {
        for (int i = 0; i < 7; i++) {
            savedDay(userId, DEC_22.minusDays(i), 5000);
        }
        HealthSummaryQueryService service = serviceAt(BEFORE_MIDNIGHT);
        Statistics statistics = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            service.getWeekly(userId);
            assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
