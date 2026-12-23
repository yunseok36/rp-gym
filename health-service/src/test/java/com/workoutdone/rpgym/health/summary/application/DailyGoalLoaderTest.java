package com.workoutdone.rpgym.health.summary.application;

import com.workoutdone.rpgym.health.activity.application.DailyGoals;
import com.workoutdone.rpgym.health.summary.adapter.out.UserHealthContextResponse;
import com.workoutdone.rpgym.health.summary.adapter.out.UserServiceClient;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummary;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class DailyGoalLoaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);

    private final DailyHealthSummaryRepository summaryRepository = mock(DailyHealthSummaryRepository.class);
    private final UserServiceClient userServiceClient = mock(UserServiceClient.class);
    private final DailyGoalLoader loader = new DailyGoalLoader(summaryRepository, userServiceClient);
    private final UUID userId = UUID.randomUUID();

    @Test
    @DisplayName("비어 있는 목표만 기본값으로 채운다")
    void fillsMissingGoals() {
        given(userServiceClient.getHealthContext(userId)).willReturn(
                new UserHealthContextResponse(new UserHealthContextResponse.DailyGoal(8000, null, 400)));

        assertThat(loader.load(userId, DATE)).isEqualTo(new DailyGoals(8000, 60, 400));
    }

    @Test
    @DisplayName("User Service가 실패하면 기본 목표를 쓴다")
    void usesDefaultsOnFailure() {
        given(userServiceClient.getHealthContext(userId)).willThrow(new IllegalStateException("연결 실패"));

        assertThat(loader.load(userId, DATE)).isEqualTo(new DailyGoals(5000, 60, 300));
    }

    @Test
    @DisplayName("그날 요약이 이미 있으면 User Service를 부르지 않는다")
    void skipsWhenSummaryExists() {
        given(summaryRepository.findByUserIdAndActivityDate(userId, DATE))
                .willReturn(Optional.of(DailyHealthSummary.createFor(userId, DATE, Instant.now())));

        loader.load(userId, DATE);

        verifyNoInteractions(userServiceClient);
    }
}
