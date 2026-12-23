package com.workoutdone.rpgym.game.quest.adapter.in.web.dto;

import com.workoutdone.rpgym.game.quest.application.QuestSuggestionView;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record QuestSuggestionListResponse(
        List<Item> suggestions
) {
    public record Item(
            UUID suggestionId,
            String title,
            String metric,
            int targetValue,
            Instant expiresAt
    ) {
    }

    public static QuestSuggestionListResponse from(List<QuestSuggestionView> views) {
        return new QuestSuggestionListResponse(views.stream()
                .map(view -> new Item(view.suggestionId(), view.title(), view.metric().name(),
                        view.targetValue(), view.expiresAt()))
                .toList());
    }
}
