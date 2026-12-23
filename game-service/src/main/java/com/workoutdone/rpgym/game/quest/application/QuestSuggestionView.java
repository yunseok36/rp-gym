package com.workoutdone.rpgym.game.quest.application;

import com.workoutdone.rpgym.game.quest.domain.Metric;
import com.workoutdone.rpgym.game.quest.domain.aggregate.QuestSuggestion;

import java.time.Instant;
import java.util.UUID;

public record QuestSuggestionView(
        UUID suggestionId,
        String title,
        Metric metric,
        int targetValue,
        Instant expiresAt
) {
    public static QuestSuggestionView from(QuestSuggestion suggestion) {
        return new QuestSuggestionView(suggestion.getSuggestionId(), suggestion.getTitle(),
                suggestion.getMetric(), suggestion.getTargetVal(), suggestion.getExpiresAt());
    }
}
