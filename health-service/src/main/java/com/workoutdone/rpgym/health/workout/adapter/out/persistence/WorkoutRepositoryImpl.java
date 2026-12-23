package com.workoutdone.rpgym.health.workout.adapter.out.persistence;

import com.workoutdone.rpgym.health.workout.domain.Workout;
import com.workoutdone.rpgym.health.workout.domain.WorkoutRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class WorkoutRepositoryImpl implements WorkoutRepository {

    private final WorkoutJpaRepository jpaRepository;

    @Override
    public void lockByUserId(UUID userId) {
        jpaRepository.lock(userId.toString());
    }

    @Override
    public Workout save(Workout workout) {
        return jpaRepository.save(workout);
    }

    @Override
    public void delete(Workout workout) {
        jpaRepository.delete(workout);
    }

    @Override
    public Optional<Workout> findById(UUID workoutId) {
        return jpaRepository.findById(workoutId);
    }

    @Override
    public List<Workout> findByUserIdAndActivityDate(UUID userId, LocalDate activityDate) {
        return jpaRepository.findByUserIdAndActivityDateOrderByCreatedAtAscWorkoutIdAsc(userId, activityDate);
    }
}
