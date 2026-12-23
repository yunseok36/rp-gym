package com.workoutdone.rpgym.health.workout.application;

import java.util.UUID;

public interface WorkoutUseCase {

    /** 오늘(KST) 한 운동을 한 건 입력하고 하루 누적값에 반영한다. */
    RegisterWorkoutResult register(WorkoutCommand command);

    /** 오늘 입력한 자기 운동을 수정하고 하루 누적값을 다시 계산한다. */
    WorkoutView update(WorkoutCommand command);

    /** 오늘 입력한 자기 운동을 삭제하고 하루 누적값을 다시 계산한다. */
    void delete(UUID userId, UUID workoutId);

    /** 오늘(KST) 직접 입력한 운동을 입력한 순서대로 돌려준다. */
    DailyWorkoutsView getToday(UUID userId);
}
