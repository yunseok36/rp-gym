package com.workoutdone.rpgym.game.quest.adapter.in.web;

import com.workoutdone.rpgym.game.quest.application.QuestSuggestionAcceptService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// 유저가 Slack 카드에서 수락이나 거절을 누르면 알림 담당 서비스가 여기로 HTTP 를 보낸다.
// 인증 주체는 게이트웨이가 넣어주는 X-User-Id 헤더에서 얻는다. 다른 컨트롤러와 같다.
// 헤더가 없으면 예외 처리기가 401 로 만든다. 게이트웨이를 거쳤다면 반드시 있어야 하는 값이다.
// 웹에서 부르는 API 는 MyQuestSuggestionController 다. 처리하는 서비스는 같다.
@RestController
@RequestMapping("/api/v2/internal/games/quest-suggestions")
@RequiredArgsConstructor
public class QuestSuggestionController {

    private final QuestSuggestionAcceptService questSuggestionAcceptService;

    // 수락하면 퀘스트가 만들어지므로 201 이다.
    // 본문으로 만들어진 퀘스트를 돌려주는데, 진행 중인 퀘스트 조회 API 와 같은 모양이다.
    @PostMapping("/{suggestionId}/accept")
    public ResponseEntity<Object> accept(
            @PathVariable UUID suggestionId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return SuggestionDecisionResponse.of(questSuggestionAcceptService.accept(suggestionId, userId));
    }

    // 거절은 제안을 닫기만 하고 만들어지는 것이 없어서 본문이 없다. 그래서 204 다.
    @PostMapping("/{suggestionId}/reject")
    public ResponseEntity<Object> reject(
            @PathVariable UUID suggestionId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return SuggestionDecisionResponse.of(questSuggestionAcceptService.reject(suggestionId, userId));
    }
}
