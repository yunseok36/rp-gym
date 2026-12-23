package com.workoutdone.rpgym.health.workout.application;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.common.exception.CommonErrorCode;
import com.workoutdone.rpgym.health.activity.application.DailyGoals;
import com.workoutdone.rpgym.health.activity.application.HealthActivityService;
import com.workoutdone.rpgym.health.activity.application.SyncHealthActivityCommand;
import com.workoutdone.rpgym.health.activity.domain.ActivitySource;
import com.workoutdone.rpgym.health.activity.domain.HealthActivity;
import com.workoutdone.rpgym.health.activity.domain.HealthActivityRepository;
import com.workoutdone.rpgym.health.workout.domain.Workout;
import com.workoutdone.rpgym.health.workout.domain.WorkoutRepository;
import com.workoutdone.rpgym.health.workout.exception.WorkoutErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 운동 변경과 하루 누적값 반영을 한 트랜잭션으로 처리한다. */
@Service
@RequiredArgsConstructor
public class WorkoutRecorder {

    private final WorkoutRepository workoutRepository;
    private final HealthActivityRepository healthActivityRepository;
    private final HealthActivityService healthActivityService;

    @Transactional
    public RegisterWorkoutResult register(RegisterWorkoutCommand command, LocalDate today, Instant now,
                                          DailyGoals goals) {
        // 두 건이 동시에 들어오면 서로를 못 본 채 합계를 구해 한 건이 빠질 수 있다.
        workoutRepository.lockByUserId(command.userId());

        Optional<Workout> existing = workoutRepository.findById(command.workoutId());
        if (existing.isPresent()) {
            if (!existing.get().isOwnedBy(command.userId())) {
                throw new BaseException(WorkoutErrorCode.WORKOUT_ID_CONFLICT);
            }
            return new RegisterWorkoutResult(WorkoutView.of(existing.get()), false);
        }

        Optional<HealthActivity> latest = healthActivityRepository.findLatestSnapshot(command.userId(), today);
        if (latest.isPresent() && latest.get().getSource() != ActivitySource.MANUAL) {
            throw new BaseException(WorkoutErrorCode.DEVICE_DATA_EXISTS);
        }

        Workout workout = workoutRepository.save(Workout.create(
                command.workoutId(), command.userId(), today, command.type(),
                command.activeMinutes(), command.steps(), command.activeCalories()));

        syncDailyTotal(command.userId(), today, nextMeasuredAt(now, latest), goals);
        return new RegisterWorkoutResult(WorkoutView.of(workout), true);
    }

    /** 그날 운동의 합계를 새 누적 스냅샷으로 넘긴다. 달성률과 이벤트는 기존 동기화가 처리한다. */
    private void syncDailyTotal(UUID userId, LocalDate today, Instant measuredAt, DailyGoals goals) {
        SyncHealthActivityCommand total = totalOf(userId, today, measuredAt);
        if (!total.activityDate().equals(today)) {
            // 23:59:59에 연달아 입력해 다음 측정 시각이 내일로 넘어간 경우. 저장하지 않고 다시 시도하게 한다.
            throw new BaseException(CommonErrorCode.CONFLICT);
        }
        healthActivityService.sync(total, goals);
    }

    private SyncHealthActivityCommand totalOf(UUID userId, LocalDate today, Instant measuredAt) {
        List<Workout> workouts = workoutRepository.findByUserIdAndActivityDate(userId, today);
        return new SyncHealthActivityCommand(userId, measuredAt,
                workouts.stream().mapToInt(Workout::getSteps).sum(),
                workouts.stream().mapToInt(Workout::getActiveMinutes).sum(),
                workouts.stream().mapToInt(Workout::getActiveCalories).sum(),
                ActivitySource.MANUAL);
    }

    /**
     * 측정 시각은 초 단위라, 같은 초에 두 건을 입력하면 두 번째 이벤트가 중복으로 버려진다.
     * 항상 마지막 스냅샷보다 늦은 시각을 쓴다.
     */
    private static Instant nextMeasuredAt(Instant now, Optional<HealthActivity> latest) {
        Instant candidate = now.truncatedTo(ChronoUnit.SECONDS);
        return latest.map(HealthActivity::getMeasuredAt)
                .filter(last -> !candidate.isAfter(last))
                .map(last -> last.plusSeconds(1))
                .orElse(candidate);
    }
}
