package com.workoutdone.rpgym.game.quest.adapter.out.persistence;

import com.workoutdone.rpgym.game.quest.domain.aggregate.UserLatestSnapshot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserLatestSnapshotJpaRepository extends JpaRepository<UserLatestSnapshot, UUID> {

    /** SELECT ... FOR UPDATE */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserLatestSnapshot s WHERE s.userId = :userId")
    Optional<UserLatestSnapshot> findByUserIdForUpdate(@Param("userId") UUID userId);
}
