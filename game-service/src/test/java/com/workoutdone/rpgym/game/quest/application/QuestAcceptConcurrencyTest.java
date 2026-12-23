package com.workoutdone.rpgym.game.quest.application;

import com.workoutdone.rpgym.game.config.ClockConfig;
import com.workoutdone.rpgym.game.config.JpaAuditingConfig;
import com.workoutdone.rpgym.game.outbox.adapter.out.persistence.OutboxEventRepositoryImpl;
import com.workoutdone.rpgym.game.outbox.application.OutboxRecorder;
import com.workoutdone.rpgym.game.quest.adapter.out.persistence.QuestRepositoryImpl;
import com.workoutdone.rpgym.game.quest.adapter.out.persistence.QuestSuggestionRepositoryImpl;
import com.workoutdone.rpgym.game.quest.adapter.out.persistence.UserLatestSnapshotRepositoryImpl;
import com.workoutdone.rpgym.game.quest.domain.Metric;
import com.workoutdone.rpgym.game.quest.domain.aggregate.QuestSuggestion;
import com.workoutdone.rpgym.game.quest.domain.aggregate.UserLatestSnapshot;
import com.workoutdone.rpgym.game.quest.domain.repo.QuestSuggestionRepository;
import com.workoutdone.rpgym.game.quest.domain.repo.UserLatestSnapshotRepository;
import com.workoutdone.rpgym.game.quest.domain.vo.Snapshot;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** 같은 사용자의 수락과 거절이 동시에 들어오는 경우. 유니크 제약과 잠금이 필요해 실제 PostgreSQL에서 확인한다. */
@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.schemas=game_service"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JpaAuditingConfig.class, ClockConfig.class, JacksonAutoConfiguration.class, QuestSuggestionAcceptService.class, RewardPolicy.class,
        OutboxRecorder.class, OutboxEventRepositoryImpl.class, QuestRepositoryImpl.class,
        QuestSuggestionRepositoryImpl.class, UserLatestSnapshotRepositoryImpl.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class QuestAcceptConcurrencyTest {

    private static final int ROUNDS = 30;

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static ExecutorService pool;

    @Autowired QuestSuggestionAcceptService service;
    @Autowired QuestSuggestionRepository suggestions;
    @Autowired UserLatestSnapshotRepository snapshots;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeAll
    static void openPool() {
        pool = Executors.newFixedThreadPool(2);
    }

    @AfterAll
    static void closePool() {
        pool.shutdownNow();
    }

    @Test
    @DisplayName("같은 제안을 동시에 두 번 수락하면 한 번만 성공하고 나머지는 이미 처리됐다고 답한다")
    void acceptSameSuggestionTwice() throws Exception {
        Map<String, Integer> outcomes = new TreeMap<>();
        for (int i = 0; i < ROUNDS; i++) {
            UUID userId = userWithSnapshot();
            UUID suggestionId = suggest(userId);
            count(outcomes, race(() -> service.accept(suggestionId, userId), () -> service.accept(suggestionId, userId))
                    + " 퀘스트=" + activeQuests(userId));
        }
        assertThat(outcomes).containsOnlyKeys("[ALREADY_DECIDED, Accepted] 퀘스트=1");
    }

    @Test
    @DisplayName("서로 다른 제안을 동시에 수락해도 진행 중인 퀘스트는 하나다")
    void acceptDifferentSuggestions() throws Exception {
        Map<String, Integer> outcomes = new TreeMap<>();
        for (int i = 0; i < ROUNDS; i++) {
            UUID userId = userWithSnapshot();
            UUID first = suggest(userId);
            UUID second = suggest(userId);
            count(outcomes, race(() -> service.accept(first, userId), () -> service.accept(second, userId))
                    + " 퀘스트=" + activeQuests(userId));
        }
        assertThat(outcomes).containsOnlyKeys("[Accepted, QUEST_ALREADY_ACTIVE] 퀘스트=1");
    }

    @Test
    @DisplayName("같은 제안의 수락과 거절이 겹치면 먼저 처리된 쪽만 성공한다")
    void acceptAndReject() throws Exception {
        Map<String, Integer> outcomes = new TreeMap<>();
        for (int i = 0; i < ROUNDS; i++) {
            UUID userId = userWithSnapshot();
            UUID suggestionId = suggest(userId);
            count(outcomes, race(() -> service.accept(suggestionId, userId), () -> service.reject(suggestionId, userId))
                    + " 퀘스트=" + activeQuests(userId)
                    + " 제안=" + suggestions.findById(suggestionId).orElseThrow().getStatus());
        }
        assertThat(outcomes.keySet()).isSubsetOf(
                "[ALREADY_DECIDED, Accepted] 퀘스트=1 제안=ACCEPTED",
                "[ALREADY_DECIDED, Rejected] 퀘스트=0 제안=REJECTED");
    }

    /** 두 요청을 같은 순간에 시작하고 결과를 이름순으로 돌려준다. */
    private List<String> race(Callable<SuggestionDecision> first, Callable<SuggestionDecision> second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        List<Future<String>> futures = new ArrayList<>();
        for (Callable<SuggestionDecision> request : List.of(first, second)) {
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    SuggestionDecision decision = request.call();
                    return decision instanceof SuggestionDecision.Failed failed
                            ? failed.reason().name() : decision.getClass().getSimpleName();
                } catch (Exception e) {
                    return e.getClass().getSimpleName();
                }
            }));
        }
        return List.of(futures.get(0).get(), futures.get(1).get()).stream().sorted().toList();
    }

    private static void count(Map<String, Integer> outcomes, String outcome) {
        outcomes.merge(outcome, 1, Integer::sum);
    }

    private static Instant measuredAt() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(1);
    }

    private static LocalDate dateOf(Instant instant) {
        return instant.atZone(ZoneId.of("Asia/Seoul")).toLocalDate();
    }

    private UUID userWithSnapshot() {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        snapshots.save(UserLatestSnapshot.create(userId, new Snapshot(dateOf(now), now, 3000, 31, 155)));
        return userId;
    }

    private UUID suggest(UUID userId) {
        Instant basedOn = measuredAt();
        return suggestions.save(QuestSuggestion.create(UUID.randomUUID(), userId, "1,500보 더 걷기", Metric.STEPS, 1500,
                dateOf(basedOn), basedOn, basedOn.plus(Duration.ofMinutes(30)))).getSuggestionId();
    }

    private int activeQuests(UUID userId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM game_service.quests WHERE user_id = ? AND status = 'ACTIVE'", Integer.class, userId);
    }
}
