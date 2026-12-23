package com.workoutdone.rpgym.health.activity.application;

import com.workoutdone.rpgym.health.activity.domain.ActivitySource;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class HealthActivitySyncRetryerTest {

    private final HealthActivityService service = mock(HealthActivityService.class);
    private final DailyProgressUpdatePort port = mock(DailyProgressUpdatePort.class);
    private final HealthActivitySyncRetryer retryer = new HealthActivitySyncRetryer(service, port, new ConflictRetrier());

    private final SyncHealthActivityCommand command = new SyncHealthActivityCommand(
            UUID.randomUUID(), Instant.parse("2026-12-22T03:00:00Z"), 1000, 10, 50, ActivitySource.HEALTH_CONNECT);
    private final HealthActivitySyncResult result = new HealthActivitySyncResult(null, true);

    private final DailyGoals goals = new DailyGoals(8000, 60, 400);

    @BeforeEach
    void setUp() {
        given(port.loadGoals(command.userId(), LocalDate.of(2026, 12, 22))).willReturn(goals);
    }

    private static DataIntegrityViolationException violation(String sqlState) {
        return new DataIntegrityViolationException("제약 위반",
                new ConstraintViolationException("제약 위반", new SQLException("제약 위반", sqlState), "constraint"));
    }

    @Test
    @DisplayName("중복 키와 버전 충돌이면 다시 시도해 성공하고, 목표는 한 번만 조회한다")
    void retriesOnConflict() {
        given(service.sync(command, goals))
                .willThrow(violation("23505"))
                .willThrow(new OptimisticLockingFailureException("버전 충돌"))
                .willReturn(result);

        assertThat(retryer.sync(command)).isSameAs(result);
        verify(service, times(3)).sync(command, goals);
        verify(port, times(1)).loadGoals(any(), any());
    }

    @Test
    @DisplayName("계속 충돌하면 3번 만에 포기하고 원래 예외를 던진다")
    void givesUpAfterThreeAttempts() {
        OptimisticLockingFailureException conflict = new OptimisticLockingFailureException("버전 충돌");
        given(service.sync(command, goals)).willThrow(conflict);

        assertThatThrownBy(() -> retryer.sync(command)).isSameAs(conflict);
        verify(service, times(3)).sync(command, goals);
    }

    @Test
    @DisplayName("충돌이 아닌 오류는 다시 시도하지 않는다")
    void doesNotRetryOtherErrors() {
        DataIntegrityViolationException notNull = violation("23502");
        given(service.sync(command, goals)).willThrow(notNull);

        assertThatThrownBy(() -> retryer.sync(command)).isSameAs(notNull);
        verify(service, times(1)).sync(command, goals);
    }
}
