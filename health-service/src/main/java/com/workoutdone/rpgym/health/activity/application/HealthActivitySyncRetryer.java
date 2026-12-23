package com.workoutdone.rpgym.health.activity.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 동기화의 입구. 다른 요청과 충돌하면 새 트랜잭션으로 처음부터 다시 실행한다.
 *
 * <p>활동 기록, Outbox, 하루 요약은 한 트랜잭션이라, 같은 날의 동기화가 겹쳐 요약에서 충돌하면
 * 문제없는 활동 기록까지 롤백된다. 실패한 트랜잭션은 이어서 쓸 수 없으므로
 * 재시도는 반드시 트랜잭션 바깥인 이 클래스에서 한다.
 *
 * <p>목표도 여기서 미리 가져온다. 트랜잭션 안에서 User Service를 기다리면 그동안 DB 커넥션을 붙잡아,
 * User Service가 느려질 때 관계없는 요청까지 커넥션을 얻지 못한다.
 */
@Service
@RequiredArgsConstructor
public class HealthActivitySyncRetryer implements HealthActivitySyncUseCase {

    private final HealthActivityService healthActivityService;
    private final DailyProgressUpdatePort dailyProgressUpdatePort;
    private final ConflictRetrier conflictRetrier;

    @Override
    public HealthActivitySyncResult sync(SyncHealthActivityCommand command) {
        DailyGoals goals = dailyProgressUpdatePort.loadGoals(command.userId(), command.activityDate());

        return conflictRetrier.execute(
                "동기화 userId=" + command.userId() + " measuredAt=" + command.measuredAt(),
                () -> healthActivityService.sync(command, goals));
    }
}
