package com.workoutdone.rpgym.health.workout.integration;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.common.exception.CommonErrorCode;
import com.workoutdone.rpgym.common.exception.ErrorCode;
import com.workoutdone.rpgym.health.activity.application.HealthActivitySyncUseCase;
import com.workoutdone.rpgym.health.activity.application.SyncHealthActivityCommand;
import com.workoutdone.rpgym.health.activity.domain.ActivitySource;
import com.workoutdone.rpgym.health.outbox.application.EventPublisherPort;
import com.workoutdone.rpgym.health.summary.adapter.out.UserHealthContextResponse;
import com.workoutdone.rpgym.health.summary.adapter.out.UserServiceClient;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryQueryUseCase;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryView;
import com.workoutdone.rpgym.health.summary.application.QuestSuggestionAiPort;
import com.workoutdone.rpgym.health.workout.application.WorkoutCommand;
import com.workoutdone.rpgym.health.workout.application.RegisterWorkoutResult;
import com.workoutdone.rpgym.health.workout.application.WorkoutUseCase;
import com.workoutdone.rpgym.health.workout.application.WorkoutView;
import com.workoutdone.rpgym.health.workout.domain.WorkoutType;
import com.workoutdone.rpgym.health.workout.exception.WorkoutErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

@SpringBootTest(properties = {
        "KAFKA_BOOTSTRAP_SERVERS=localhost:1",
        "GEMINI_API_KEY=test",
        "eureka.client.enabled=false"
})
@Testcontainers
@DisplayName("운동 직접 입력 (PostgreSQL)")
class WorkoutIntegrationTest {

    /** 한국 시각으로 2026-12-01 12:00:00. 시각을 고정해 모든 입력이 같은 초에 들어온 상황을 만든다. */
    private static final Instant NOON = Instant.parse("2026-12-01T03:00:00Z");
    /** 한국 시각으로 2026-12-01 23:59:59 */
    private static final Instant LAST_SECOND = Instant.parse("2026-12-01T14:59:59Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    WorkoutUseCase workoutUseCase;
    @Autowired
    HealthActivitySyncUseCase syncUseCase;
    @Autowired
    HealthSummaryQueryUseCase summaryQueryUseCase;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    Clock clock;
    @MockitoBean
    UserServiceClient userServiceClient;
    @MockitoBean
    QuestSuggestionAiPort questSuggestionAiPort;
    @MockitoBean
    EventPublisherPort eventPublisherPort;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        given(clock.instant()).willReturn(NOON);
        given(userServiceClient.getHealthContext(any())).willReturn(new UserHealthContextResponse(null));
        given(questSuggestionAiPort.generateTitle(any(), anyInt())).willReturn("퀘스트");
    }

    private RegisterWorkoutResult register(UUID owner, UUID workoutId, int minutes, int steps, int calories) {
        return workoutUseCase.register(new WorkoutCommand(
                owner, workoutId, WorkoutType.RUNNING, minutes, steps, calories));
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject(
                "select count(*) from health_service." + table + " where user_id = ?", Integer.class, userId);
    }

    /** 발행 순서대로 이벤트에 실린 누적 운동 시간. */
    private List<Integer> publishedMinutes() {
        return jdbcTemplate.queryForList("""
                select jsonb_path_query_first(payload, '$.**.cumulative.activeMinutes')::int
                from health_service.event_outbox
                where partition_key = ? and event_type = 'HEALTH_ACTIVITY_SYNCED' order by seq""",
                Integer.class, userId.toString());
    }

    private List<Integer> achieved() {
        return summaryQueryUseCase.getToday(userId).metrics().stream()
                .map(HealthSummaryView.Metric::achieved).map(Number::intValue).toList();
    }

    private void assertRejected(Runnable work, ErrorCode expected) {
        assertThatThrownBy(work::run).isInstanceOfSatisfying(BaseException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @Test
    @DisplayName("같은 초에 두 건을 입력해도 합계가 달성률과 이벤트에 차례로 반영된다")
    void accumulatesWorkouts() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertThat(register(userId, first, 30, 4000, 250).created()).isTrue();
        assertThat(register(userId, second, 20, 0, 100).created()).isTrue();

        assertThat(achieved()).containsExactly(4000, 50, 350);
        assertThat(publishedMinutes()).containsExactly(30, 50);
        assertThat(workoutUseCase.getToday(userId).workouts()).extracting(WorkoutView::workoutId)
                .containsExactly(first, second);
    }

    @Test
    @DisplayName("같은 ID로 다시 보내면 한 건만 저장한다")
    void sameIdIsStoredOnce() {
        UUID workoutId = UUID.randomUUID();
        RegisterWorkoutResult first = register(userId, workoutId, 30, 0, 0);

        RegisterWorkoutResult again = register(userId, workoutId, 30, 0, 0);

        assertThat(again.created()).isFalse();
        assertThat(again.workout()).isEqualTo(first.workout());
        assertThat(count("workouts")).isEqualTo(1);
        assertThat(publishedMinutes()).containsExactly(30);
    }

    @Test
    @DisplayName("다른 사용자의 운동 ID는 쓸 수 없다")
    void rejectsOtherUsersId() {
        UUID workoutId = UUID.randomUUID();
        register(UUID.randomUUID(), workoutId, 30, 0, 0);

        assertRejected(() -> register(userId, workoutId, 30, 0, 0), WorkoutErrorCode.WORKOUT_ID_CONFLICT);
        assertThat(workoutUseCase.getToday(userId).workouts()).isEmpty();
    }

    @Test
    @DisplayName("오늘 기기 기록이 있으면 직접 입력을 막는다")
    void rejectsWhenDeviceDataExists() {
        syncUseCase.sync(new SyncHealthActivityCommand(
                userId, NOON.minusSeconds(60), 3000, 25, 120, ActivitySource.HEALTH_CONNECT));

        assertRejected(() -> register(userId, UUID.randomUUID(), 30, 0, 0), WorkoutErrorCode.DEVICE_DATA_EXISTS);
        assertThat(count("workouts")).isZero();
        assertThat(achieved()).containsExactly(3000, 25, 120);
    }

    @Test
    @DisplayName("측정 시각이 내일로 넘어가면 운동도 저장하지 않는다")
    void rollsBackWhenMeasuredAtCrossesMidnight() {
        given(clock.instant()).willReturn(LAST_SECOND);
        register(userId, UUID.randomUUID(), 30, 0, 0);

        assertRejected(() -> register(userId, UUID.randomUUID(), 20, 0, 0), CommonErrorCode.CONFLICT);
        assertThat(count("workouts")).isEqualTo(1);
        assertThat(publishedMinutes()).containsExactly(30);
    }

    @RepeatedTest(5)
    @DisplayName("여러 건이 동시에 들어와도 합계에서 빠지지 않는다")
    void concurrentWorkoutsAreAllCounted() throws Exception {
        int requests = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        try {
            List<Future<RegisterWorkoutResult>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return register(userId, UUID.randomUUID(), 10, 100, 5);
                }));
            }
            start.countDown();
            for (Future<RegisterWorkoutResult> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS).created()).isTrue();
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(achieved()).containsExactly(800, 80, 40);
        assertThat(publishedMinutes()).containsExactly(10, 20, 30, 40, 50, 60, 70, 80);
    }

    private WorkoutView update(UUID owner, UUID workoutId, int minutes, int steps, int calories) {
        return workoutUseCase.update(new WorkoutCommand(
                owner, workoutId, WorkoutType.WALKING, minutes, steps, calories));
    }

    @Test
    @DisplayName("수정과 삭제가 합계, 달성률, 이벤트에 차례로 반영된다")
    void updateAndDeleteRecalculateTotal() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        register(userId, first, 30, 4000, 250);
        register(userId, second, 20, 0, 100);

        assertThat(update(userId, first, 10, 1000, 50).type()).isEqualTo(WorkoutType.WALKING);
        assertThat(achieved()).containsExactly(1000, 30, 150);

        workoutUseCase.delete(userId, first);
        assertThat(achieved()).containsExactly(0, 20, 100);
        assertThat(workoutUseCase.getToday(userId).workouts()).extracting(WorkoutView::workoutId)
                .containsExactly(second);

        workoutUseCase.delete(userId, second);
        assertThat(achieved()).containsExactly(0, 0, 0);
        assertThat(publishedMinutes()).containsExactly(30, 50, 30, 20, 0);
    }

    @Test
    @DisplayName("바뀐 값이 없는 수정은 새 기록과 이벤트를 만들지 않는다")
    void unchangedUpdateIsIgnored() {
        UUID workoutId = UUID.randomUUID();
        register(userId, workoutId, 30, 0, 0);
        update(userId, workoutId, 20, 0, 0);

        update(userId, workoutId, 20, 0, 0);

        assertThat(count("health_activities")).isEqualTo(2);
        assertThat(publishedMinutes()).containsExactly(30, 20);
    }

    @Test
    @DisplayName("목표를 모두 달성한 뒤 운동을 지워도 달성 표시는 되돌리지 않는다")
    void keepsAchievementAfterDelete() {
        UUID workoutId = UUID.randomUUID();
        register(userId, workoutId, 60, 5000, 300);

        workoutUseCase.delete(userId, workoutId);

        assertThat(summaryQueryUseCase.getToday(userId).allGoalsAchieved()).isTrue();
        assertThat(achieved()).containsExactly(0, 0, 0);
    }

    @Test
    @DisplayName("다른 사용자의 운동과 없는 운동은 똑같이 찾을 수 없다고 답한다")
    void cannotChangeOthersWorkout() {
        UUID owner = UUID.randomUUID();
        UUID workoutId = UUID.randomUUID();
        register(owner, workoutId, 30, 0, 0);

        for (UUID target : List.of(workoutId, UUID.randomUUID())) {
            assertRejected(() -> update(userId, target, 1, 0, 0), WorkoutErrorCode.WORKOUT_NOT_FOUND);
            assertRejected(() -> workoutUseCase.delete(userId, target), WorkoutErrorCode.WORKOUT_NOT_FOUND);
        }
        assertThat(workoutUseCase.getToday(owner).workouts()).extracting(WorkoutView::activeMinutes)
                .containsExactly(30);
    }

    @Test
    @DisplayName("날짜가 지난 운동은 바꿀 수 없다")
    void cannotChangePastWorkout() {
        UUID workoutId = UUID.randomUUID();
        register(userId, workoutId, 30, 0, 0);
        given(clock.instant()).willReturn(LAST_SECOND.plusSeconds(1));

        assertRejected(() -> update(userId, workoutId, 1, 0, 0), WorkoutErrorCode.WORKOUT_CLOSED);
        assertRejected(() -> workoutUseCase.delete(userId, workoutId), WorkoutErrorCode.WORKOUT_CLOSED);
        assertThat(count("workouts")).isEqualTo(1);
    }

    @Test
    @DisplayName("입력한 뒤 기기 기록이 들어오면 수정과 삭제를 막고 되돌린다")
    void rejectsChangeAfterDeviceData() {
        UUID workoutId = UUID.randomUUID();
        register(userId, workoutId, 30, 0, 0);
        syncUseCase.sync(new SyncHealthActivityCommand(
                userId, NOON.plusSeconds(60), 3000, 25, 120, ActivitySource.HEALTH_CONNECT));

        assertRejected(() -> update(userId, workoutId, 1, 0, 0), WorkoutErrorCode.DEVICE_DATA_EXISTS);
        assertRejected(() -> workoutUseCase.delete(userId, workoutId), WorkoutErrorCode.DEVICE_DATA_EXISTS);
        assertThat(workoutUseCase.getToday(userId).workouts()).extracting(WorkoutView::activeMinutes)
                .containsExactly(30);
        assertThat(achieved()).containsExactly(3000, 25, 120);
    }
}
