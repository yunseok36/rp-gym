package com.workoutdone.rpgym.game.quest.domain.vo;

/**
 * {Quest.applySnapshot()}의 판정 결과.
 *
 * void로 두고 상태만 바꾸면 "완료됐는가"를 호출부가 다시 물어야 하고,
 * XP 지급 · QuestCompleted 발행의 근거가 흐려진다. 결과를 타입으로 돌려주면
 * 애플리케이션 서비스가 분기 하나로 끝난다.
 *
 *
 * switch (quest.applySnapshot(snapshot)) {
 *     case ApplyResult.Completed c -> { XP 지급 + Outbox 적재 }
 *     case ApplyResult.Progressed p -> { 진행도만 갱신 — 발행 없음 }
 *     case ApplyResult.Ignored i -> { 아무것도 안 함 + DEBUG 로그 }
 * }
 *
 *
 * sealed이므로 케이스를 빠뜨리면 컴파일이 실패한다. 판정 결과가 늘어날 때
 * 처리를 누락할 수 없게 만드는 것이 이 타입의 목적이다.
 */
public sealed interface ApplyResult {

    record Ignored(Reason reason) implements ApplyResult {}

    record Progressed(int achievedDelta) implements ApplyResult {}

    record Completed(int achievedDelta) implements ApplyResult {}

    enum Reason {
        // 이미 COMPLETED이거나 EXPIRED. 완료된 Quest에 이벤트가 더 와도 보상은 한 번뿐
        NOT_ACTIVE,
        // measuredAt이 마지막 반영 시각 이하 — 중복 도착 또는 순서 역전
        STALE_SNAPSHOT,
        // measuredAt이 만료 시각을 넘었다. 만료 후 활동은 인정하지 않음
        AFTER_EXPIRY
    }
}
