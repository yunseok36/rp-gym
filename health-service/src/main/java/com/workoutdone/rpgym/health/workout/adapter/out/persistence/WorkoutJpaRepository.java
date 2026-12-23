package com.workoutdone.rpgym.health.workout.adapter.out.persistence;

import com.workoutdone.rpgym.health.workout.domain.Workout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface WorkoutJpaRepository extends JpaRepository<Workout, UUID> {

    /** PostgreSQL 전용. 아직 저장된 행이 없는 사용자도 잠글 수 있도록 행 잠금 대신 쓴다. */
    @Query(value = "select 1 from pg_advisory_xact_lock(hashtextextended('workout:' || :userId, 0))", nativeQuery = true)
    int lock(String userId);

    List<Workout> findByUserIdAndActivityDateOrderByCreatedAtAscWorkoutIdAsc(UUID userId, LocalDate activityDate);
}
