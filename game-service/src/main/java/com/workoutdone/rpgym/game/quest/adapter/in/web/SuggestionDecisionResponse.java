package com.workoutdone.rpgym.game.quest.adapter.in.web;

import com.workoutdone.rpgym.common.response.ErrorResponse;
import com.workoutdone.rpgym.game.quest.adapter.in.web.dto.QuestResponse;
import com.workoutdone.rpgym.game.quest.application.SuggestionDecision;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 수락·거절 결과를 HTTP 응답으로 옮긴다. Slack용 내부 API와 웹용 API가 함께 쓴다.
 *
 * 실패를 예외로 만들지 않는다. 활동 날짜가 어긋났을 때는 제안을 무효로 바꾸면서 실패를 알려야 하는데,
 * 서비스에서 예외를 던지면 롤백되면서 그 상태 변경이 사라진다.
 */
final class SuggestionDecisionResponse {

    private SuggestionDecisionResponse() {
    }

    static ResponseEntity<Object> of(SuggestionDecision decision) {
        if (decision instanceof SuggestionDecision.Accepted accepted) {
            return ResponseEntity.status(HttpStatus.CREATED).body(QuestResponse.from(accepted.quest()));
        }
        if (decision instanceof SuggestionDecision.Rejected) {
            return ResponseEntity.noContent().build();
        }
        if (decision instanceof SuggestionDecision.Failed failed) {
            SuggestionErrorCode errorCode = SuggestionErrorCode.of(failed.reason());
            return ResponseEntity
                    .status(errorCode.getStatus())
                    // 로그와 응답을 같은 식별자로 묶는다.
                    .body(ErrorResponse.of(errorCode.getCode(), errorCode.getMessage(), MDC.get("traceId")));
        }
        // 판정 결과는 봉인된 타입이라 위 셋이 전부다.
        throw new IllegalStateException("처리하지 않은 판정 결과다: " + decision);
    }
}
