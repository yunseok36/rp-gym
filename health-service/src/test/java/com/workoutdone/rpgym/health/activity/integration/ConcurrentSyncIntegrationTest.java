package com.workoutdone.rpgym.health.activity.integration;

import com.workoutdone.rpgym.health.outbox.application.EventPublisherPort;
import com.workoutdone.rpgym.health.summary.adapter.out.UserServiceClient;
import com.workoutdone.rpgym.health.summary.application.QuestSuggestionAiPort;
import com.workoutdone.rpgym.health.summary.domain.DailyGoalProgressRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** 같은 사용자의 동기화가 동시에 들어와도 측정 기록이 사라지지 않아야 한다. */
@SpringBootTest(properties = {
        "KAFKA_BOOTSTRAP_SERVERS=localhost:1",
        "GEMINI_API_KEY=test",
        "eureka.client.enabled=false",
        "rpgym.synthetic.enabled=false",
        "management.tracing.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("동시 동기화 (PostgreSQL)")
class ConcurrentSyncIntegrationTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    MockMvc mockMvc;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    UserServiceClient userServiceClient;
    @MockitoBean
    QuestSuggestionAiPort questSuggestionAiPort;
    @MockitoBean
    EventPublisherPort eventPublisherPort;
    @MockitoSpyBean
    DailyGoalProgressRepository progressRepository;

    private final UUID userId = UUID.randomUUID();
    /** 어제 정오(KST). 미래 시각 검증과 자정 경계의 영향을 받지 않는다. */
    private final Instant noon = LocalDate.now(KST).minusDays(1).atTime(12, 0).atZone(KST).toInstant();

    private final CyclicBarrier bothRequests = new CyclicBarrier(2);
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicInteger met = new AtomicInteger();

    /** 처음 두 번의 호출만 서로를 기다린다. 충돌 뒤의 재시도는 멈추지 않는다. */
    private void waitForOther() {
        if (calls.incrementAndGet() > 2) {
            return;
        }
        try {
            bothRequests.await(3, TimeUnit.SECONDS);
            met.incrementAndGet();
        } catch (Exception e) {
            // 만나지 못하면 met이 2가 되지 않아 테스트가 실패한다.
        }
    }

    /** 지표 저장은 트랜잭션 안에서 "오늘 요약 없음"을 확인한 뒤, 커밋 전에 일어난다. */
    private void meetBeforeCreatingSummary() {
        doAnswer(invocation -> {
            waitForOther();
            return invocation.callRealMethod();
        }).when(progressRepository).saveAll(any());
    }

    private MockHttpServletResponse sync(Instant measuredAt, int steps) {
        try {
            MockHttpServletResponse response = mockMvc.perform(post("/api/v1/health-activities/sync")
                    .header("X-User-Id", userId.toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"measuredAt":"%s","steps":%d,"activeMinutes":10,"activeCalories":50,"source":"HEALTH_CONNECT"}
                            """.formatted(measuredAt, steps))).andReturn().getResponse();
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            return response;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private List<MockHttpServletResponse> syncTogether(int firstSteps, Instant first, int secondSteps, Instant second) {
        CompletableFuture<MockHttpServletResponse> a = CompletableFuture.supplyAsync(() -> sync(first, firstSteps));
        CompletableFuture<MockHttpServletResponse> b = CompletableFuture.supplyAsync(() -> sync(second, secondSteps));
        return List.of(a.orTimeout(30, TimeUnit.SECONDS).join(), b.orTimeout(30, TimeUnit.SECONDS).join());
    }

    private int count(String table, String column) {
        return jdbcTemplate.queryForObject(
                "select count(*) from health_service." + table + " where " + column + " = ?",
                Integer.class, table.equals("event_outbox") ? userId.toString() : userId);
    }

    /** 두 요청이 실제로 겹쳤는지와, 처리 순서와 상관없이 최종 상태가 맞는지 확인한다. */
    private void assertStored(List<MockHttpServletResponse> responses, int expectedRows, int expectedSteps,
                              Integer... expectedStatuses) throws Exception {
        String bodies = responses.get(0).getContentAsString() + "\n" + responses.get(1).getContentAsString();
        Integer steps = jdbcTemplate.queryForObject(
                "select total_steps from health_service.daily_health_summaries where user_id = ?", Integer.class, userId);
        assertSoftly(softly -> {
            softly.assertThat(met.get()).as("동시에 만난 요청").isEqualTo(2);
            softly.assertThat(responses).as(bodies).extracting(MockHttpServletResponse::getStatus)
                    .containsExactlyInAnyOrder(expectedStatuses);
            softly.assertThat(count("health_activities", "user_id")).as("활동 기록").isEqualTo(expectedRows);
            softly.assertThat(count("event_outbox", "partition_key")).as("Outbox 이벤트").isEqualTo(expectedRows);
            softly.assertThat(steps).as("요약 걸음 수").isEqualTo(expectedSteps);
        });
    }

    @RepeatedTest(5)
    @DisplayName("하루 첫 동기화 두 건이 겹쳐도 둘 다 저장된다")
    void firstSyncsOverlap() throws Exception {
        meetBeforeCreatingSummary();

        assertStored(syncTogether(1000, noon, 2000, noon.plusSeconds(60)), 2, 2000, 201, 201);
    }

    @RepeatedTest(5)
    @DisplayName("이미 요약이 있는 날의 동기화 두 건이 겹쳐도 둘 다 저장된다")
    void laterSyncsOverlap() throws Exception {
        sync(noon.minusSeconds(60), 500);
        // 진행 상황 조회는 같은 버전의 요약을 읽은 뒤, 커밋 전에 일어난다.
        doAnswer(invocation -> {
            waitForOther();
            return invocation.callRealMethod();
        }).when(progressRepository).findBySummaryId(any());

        assertStored(syncTogether(1000, noon, 2000, noon.plusSeconds(60)), 3, 2000, 201, 201);
    }

    @RepeatedTest(5)
    @DisplayName("같은 요청이 동시에 두 번 오면 하나만 저장하고 둘 다 성공으로 답한다")
    void sameSyncTwice() throws Exception {
        meetBeforeCreatingSummary();

        assertStored(syncTogether(1000, noon, 1000, noon), 1, 1000, 201, 200);
    }
}
