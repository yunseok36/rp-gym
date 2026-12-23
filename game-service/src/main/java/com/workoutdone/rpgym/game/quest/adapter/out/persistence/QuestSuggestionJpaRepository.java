package com.workoutdone.rpgym.game.quest.adapter.out.persistence;

import com.workoutdone.rpgym.game.quest.domain.SuggestionStatus;
import com.workoutdone.rpgym.game.quest.domain.aggregate.QuestSuggestion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface QuestSuggestionJpaRepository extends JpaRepository<QuestSuggestion, UUID> {

    List<QuestSuggestion> findByUserIdAndStatusAndActivityDateAndExpiresAtAfterOrderByExpiresAtDesc(
            UUID userId, SuggestionStatus status, LocalDate activityDate, Instant now);
}
