package com.workoutdone.rpgym.game.quest.application;

import com.workoutdone.rpgym.game.config.JpaAuditingConfig;
import com.workoutdone.rpgym.game.quest.adapter.out.persistence.QuestSuggestionRepositoryImpl;
import com.workoutdone.rpgym.game.quest.domain.Metric;
import com.workoutdone.rpgym.game.quest.domain.aggregate.QuestSuggestion;
import com.workoutdone.rpgym.game.quest.domain.repo.QuestSuggestionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.schemas=game_service"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JpaAuditingConfig.class, QuestSuggestionRepositoryImpl.class})
class QuestSuggestionQueryServiceTest {

    private static final Instant NOON = Instant.parse("2026-12-23T03:00:00Z"); // KST 12:00
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired QuestSuggestionRepository repository;

    private final UUID userId = UUID.randomUUID();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    @DisplayName("대기 중이고 만료되지 않은 내 제안만 최신순으로 준다")
    void returnsOnlyAcceptable() {
        UUID older = save(userId, TODAY, NOON.minus(Duration.ofMinutes(29))).getSuggestionId();
        UUID newer = save(userId, TODAY, NOON.minus(Duration.ofMinutes(1))).getSuggestionId();
        save(userId, TODAY, NOON.minus(Duration.ofMinutes(30))); // 방금 만료됐다
        save(UUID.randomUUID(), TODAY, NOON);
        QuestSuggestion rejected = save(userId, TODAY, NOON);
        rejected.reject(NOON);
        repository.save(rejected);

        assertThat(serviceAt(NOON).findAcceptable(userId)).extracting(QuestSuggestionView::suggestionId)
                .containsExactly(newer, older);
    }

    @Test
    @DisplayName("자정이 지나면 만료 전이라도 어제 제안은 주지 않는다")
    void excludesYesterday() {
        Instant lateNight = Instant.parse("2026-12-23T14:50:00Z"); // KST 23:50
        save(userId, TODAY, lateNight);

        assertThat(serviceAt(lateNight.plus(Duration.ofMinutes(9))).findAcceptable(userId)).hasSize(1);
        assertThat(serviceAt(lateNight.plus(Duration.ofMinutes(10))).findAcceptable(userId)).isEmpty();
    }

    private QuestSuggestionQueryService serviceAt(Instant now) {
        return new QuestSuggestionQueryService(repository, Clock.fixed(now, ZoneOffset.UTC));
    }

    private QuestSuggestion save(UUID owner, LocalDate date, Instant basedOn) {
        return repository.save(QuestSuggestion.create(UUID.randomUUID(), owner, "1,500보 더 걷기", Metric.STEPS, 1500,
                date, basedOn, basedOn.plus(Duration.ofMinutes(30))));
    }
}
