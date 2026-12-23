package com.workoutdone.rpgym.health.activity.application;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 다른 요청과 충돌한 작업을 처음부터 다시 실행한다.
 * 실패한 트랜잭션은 이어서 쓸 수 없으므로 반드시 트랜잭션 바깥에서 부른다.
 */
@Slf4j
@Component
public class ConflictRetrier {

    private static final String UNIQUE_VIOLATION = "23505";

    private final RetryTemplate retryTemplate = RetryTemplate.builder()
            .maxAttempts(3)
            // 충돌한 요청들이 같은 순간에 다시 부딪히지 않게 간격을 무작위로 둔다.
            .uniformRandomBackoff(20, 100)
            .retryOn(ConflictRetrier::isConflict)
            .build();

    /** @param target 로그에 남길 작업 설명 */
    public <T> T execute(String target, Supplier<T> work) {
        return retryTemplate.execute(context -> {
            if (context.getRetryCount() > 0) {
                log.info("동시 요청과 충돌해 다시 시도한다. {} 재시도={}", target, context.getRetryCount());
            }
            return work.get();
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
