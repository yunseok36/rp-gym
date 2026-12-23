package com.workoutdone.rpgym.health.workout.application;

import com.workoutdone.rpgym.health.activity.application.ConflictRetrier;
import com.workoutdone.rpgym.health.activity.application.DailyGoals;
import com.workoutdone.rpgym.health.activity.application.DailyProgressUpdatePort;
import com.workoutdone.rpgym.health.workout.domain.WorkoutRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * 직접 입력의 입구. 목표 조회와 재시도는 트랜잭션 밖에서 해야 하므로 이 클래스에 @Transactional을 붙이지 않는다.
 * 저장은 {@link WorkoutRecorder}가 한다.
 */
@Service
@RequiredArgsConstructor
public class WorkoutService implements WorkoutUseCase {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final WorkoutRepository workoutRepository;
    private final WorkoutRecorder workoutRecorder;
    private final DailyProgressUpdatePort dailyProgressUpdatePort;
    private final ConflictRetrier conflictRetrier;
    private final Clock clock;

    @Override
    public RegisterWorkoutResult register(RegisterWorkoutCommand command) {
        // 처리 중에 자정이 지나도 날짜가 바뀌지 않도록 시각을 한 번만 읽는다.
        Instant now = clock.instant();
        LocalDate today = now.atZone(KST).toLocalDate();
        DailyGoals goals = dailyProgressUpdatePort.loadGoals(command.userId(), today);

        return conflictRetrier.execute("운동 입력 userId=" + command.userId(),
                () -> workoutRecorder.register(command, today, now, goals));
    }

    @Override
    public DailyWorkoutsView getToday(UUID userId) {
        LocalDate today = clock.instant().atZone(KST).toLocalDate();
        return new DailyWorkoutsView(today, workoutRepository.findByUserIdAndActivityDate(userId, today).stream()
                .map(WorkoutView::of)
                .toList());
    }
}
