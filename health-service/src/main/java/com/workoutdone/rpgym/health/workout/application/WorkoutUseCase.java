package com.workoutdone.rpgym.health.workout.application;

import java.util.UUID;

public interface WorkoutUseCase {

    /** 오늘(KST) 한 운동을 한 건 입력하고 하루 누적값에 반영한다. */
    RegisterWorkoutResult register(RegisterWorkoutCommand command);

    /** 오늘(KST) 직접 입력한 운동을 입력한 순서대로 돌려준다. */
    DailyWorkoutsView getToday(UUID userId);
}
