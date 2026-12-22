package com.workoutdone.rpgym.health.summary.integration;

import com.workoutdone.rpgym.health.config.JpaAuditingConfig;
import com.workoutdone.rpgym.health.summary.adapter.out.persistence.DailyGoalProgressRepositoryImpl;
import com.workoutdone.rpgym.health.summary.adapter.out.persistence.DailyHealthSummaryRepositoryImpl;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryQueryService;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryView;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgress;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgressRepository;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummary;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import com.workoutdone.rpgym.health.summary.domain.MetricType;
import jakarta.persistence.EntityManager;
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
@DisplayName("오늘 달성률 조회 (PostgreSQL)")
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
        entityManager.flush();
        entityManager.clear();
        return new HealthSummaryQueryService(
                summaryRepository, progressRepository, Clock.fixed(now, ZoneOffset.UTC)
        ).getToday(targetUserId);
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
}
