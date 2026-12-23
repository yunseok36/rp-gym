package com.workoutdone.rpgym.health.workout.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutRepository {

    /** 같은 사용자의 운동 변경을 한 건씩 처리하게 한다. 잠금은 트랜잭션이 끝나면 풀린다. */
    void lockByUserId(UUID userId);

    Workout save(Workout workout);

    void delete(Workout workout);

    Optional<Workout> findById(UUID workoutId);

    /** 입력한 순서대로 돌려준다. */
    List<Workout> findByUserIdAndActivityDate(UUID userId, LocalDate activityDate);
}
