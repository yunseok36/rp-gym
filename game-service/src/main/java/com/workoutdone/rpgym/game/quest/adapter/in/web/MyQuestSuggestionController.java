package com.workoutdone.rpgym.game.quest.adapter.in.web;

import com.workoutdone.rpgym.game.quest.adapter.in.web.dto.QuestSuggestionListResponse;
import com.workoutdone.rpgym.game.quest.application.QuestSuggestionAcceptService;
import com.workoutdone.rpgym.game.quest.application.QuestSuggestionQueryService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 웹에서 받은 퀘스트 제안을 보고 수락하거나 거절한다. 규칙은 docs/quest-suggestion.md에 있다. */
@RestController
@RequestMapping("/api/v1/games/quest-suggestions")
@RequiredArgsConstructor
public class MyQuestSuggestionController {

    private final QuestSuggestionQueryService questSuggestionQueryService;
    private final QuestSuggestionAcceptService questSuggestionAcceptService;

    /** 지금 수락할 수 있는 내 제안. 없으면 빈 목록. */
    @GetMapping
    public ResponseEntity<QuestSuggestionListResponse> getMySuggestions(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(QuestSuggestionListResponse.from(questSuggestionQueryService.findAcceptable(userId)));
    }

    @PostMapping("/{suggestionId}/accept")
    public ResponseEntity<Object> accept(
            @PathVariable UUID suggestionId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return SuggestionDecisionResponse.of(questSuggestionAcceptService.accept(suggestionId, userId));
    }

    @PostMapping("/{suggestionId}/reject")
    public ResponseEntity<Object> reject(
            @PathVariable UUID suggestionId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return SuggestionDecisionResponse.of(questSuggestionAcceptService.reject(suggestionId, userId));
    }
}
