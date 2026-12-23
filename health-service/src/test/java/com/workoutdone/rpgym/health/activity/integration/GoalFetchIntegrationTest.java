package com.workoutdone.rpgym.health.activity.integration;

import com.workoutdone.rpgym.health.activity.application.HealthActivitySyncUseCase;
import com.workoutdone.rpgym.health.activity.application.SyncHealthActivityCommand;
import com.workoutdone.rpgym.health.activity.domain.ActivitySource;
import com.workoutdone.rpgym.health.outbox.application.EventPublisherPort;
import com.workoutdone.rpgym.health.summary.adapter.out.UserHealthContextResponse;
import com.workoutdone.rpgym.health.summary.adapter.out.UserServiceClient;
import com.workoutdone.rpgym.health.summary.application.QuestSuggestionAiPort;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "KAFKA_BOOTSTRAP_SERVERS=localhost:1",
        "GEMINI_API_KEY=test",
        "eureka.client.enabled=false",
        // 주기 작업이 커넥션을 쓰면 사용 중인 커넥션 수가 흔들린다.
        "rpgym.outbox.poll-interval=3600000",
        "rpgym.outbox.backlog-refresh-interval=3600000"
})
@Testcontainers
@DisplayName("첫 동기화의 목표 조회 (PostgreSQL)")
class GoalFetchIntegrationTest {

    /** 한국 시각으로 2026-12-01 12:00:00 */
    private static final Instant NOON = Instant.parse("2026-12-01T03:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    HealthActivitySyncUseCase syncUseCase;
    @Autowired
    HikariDataSource dataSource;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    UserServiceClient userServiceClient;
    @MockitoBean
    QuestSuggestionAiPort questSuggestionAiPort;
    @MockitoBean
    EventPublisherPort eventPublisherPort;

    private void sync(UUID userId, Instant measuredAt) {
        syncUseCase.sync(new SyncHealthActivityCommand(
                userId, measuredAt, 1000, 10, 50, ActivitySource.HEALTH_CONNECT));
    }

    @Test
    @DisplayName("User Service를 기다리는 동안 DB 커넥션을 쓰지 않는다")
    void holdsNoConnectionWhileWaiting() {
        AtomicInteger activeConnections = new AtomicInteger(-1);
        given(userServiceClient.getHealthContext(any())).willAnswer(invocation -> {
            activeConnections.set(dataSource.getHikariPoolMXBean().getActiveConnections());
            return new UserHealthContextResponse(null);
        });

        sync(UUID.randomUUID(), NOON);

        assertThat(activeConnections).hasValue(0);
    }

    @Test
    @DisplayName("가져온 목표를 저장하고, 같은 날의 다음 동기화에서는 다시 조회하지 않는다")
    void storesGoalsOncePerDay() {
        UUID userId = UUID.randomUUID();
        given(userServiceClient.getHealthContext(userId)).willReturn(
                new UserHealthContextResponse(new UserHealthContextResponse.DailyGoal(8000, 70, 400)));

        sync(userId, NOON);
        sync(userId, NOON.plusSeconds(60));

        verify(userServiceClient, times(1)).getHealthContext(userId);
        assertThat(jdbcTemplate.queryForList("""
                select target_value::int from health_service.daily_goal_progress
                where user_id = ? order by target_value""", Integer.class, userId))
                .containsExactly(70, 400, 8000);
    }
}
