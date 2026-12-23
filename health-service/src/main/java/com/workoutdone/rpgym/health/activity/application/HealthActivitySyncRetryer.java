package com.workoutdone.rpgym.health.activity.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.retry.support.RetryTemplate;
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
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthActivitySyncRetryer implements HealthActivitySyncUseCase {

    private static final String UNIQUE_VIOLATION = "23505";

    private final HealthActivityService healthActivityService;
    private final DailyProgressUpdatePort dailyProgressUpdatePort;

    private final RetryTemplate retryTemplate = RetryTemplate.builder()
            .maxAttempts(3)
            // 충돌한 요청들이 같은 순간에 다시 부딪히지 않게 간격을 무작위로 둔다.
            .uniformRandomBackoff(20, 100)
            .retryOn(HealthActivitySyncRetryer::isConflict)
            .build();

    @Override
    public HealthActivitySyncResult sync(SyncHealthActivityCommand command) {
        DailyGoals goals = dailyProgressUpdatePort.loadGoals(command.userId(), command.activityDate());

        return retryTemplate.execute(context -> {
            if (context.getRetryCount() > 0) {
                log.info("동시 요청과 충돌해 동기화를 다시 시도한다. userId={} measuredAt={} 재시도={}",
                        command.userId(), command.measuredAt(), context.getRetryCount());
            }
            return healthActivityService.sync(command, goals);
        });
    }

    /** 다시 실행하면 풀리는 충돌만 고른다. NOT NULL 위반 같은 오류는 다시 해도 똑같이 실패한다. */
    private static boolean isConflict(Throwable e) {
        if (e instanceof OptimisticLockingFailureException) {
            return true;
        }
        return e instanceof DataIntegrityViolationException
                && e.getCause() instanceof ConstraintViolationException violation
                && UNIQUE_VIOLATION.equals(violation.getSQLState());
    }
}
