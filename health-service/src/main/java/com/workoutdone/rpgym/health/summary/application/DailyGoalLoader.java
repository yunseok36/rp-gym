package com.workoutdone.rpgym.health.summary.application;

import com.workoutdone.rpgym.health.activity.application.DailyGoals;
import com.workoutdone.rpgym.health.summary.adapter.out.UserHealthContextResponse;
import com.workoutdone.rpgym.health.summary.adapter.out.UserServiceClient;
import com.workoutdone.rpgym.health.summary.domain.DailyHealthSummaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 하루 요약을 만들 때 쓸 목표를 User Service에서 가져온다.
 *
 * <p>응답을 기다리는 동안 DB 커넥션을 붙잡지 않도록 트랜잭션 밖에서 호출해야 한다.
 * 같은 이유로 이 클래스에 @Transactional을 붙이지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DailyGoalLoader {

    static final DailyGoals DEFAULT_GOALS = new DailyGoals(5000, 60, 300);

    private final DailyHealthSummaryRepository summaryRepository;
    private final UserServiceClient userServiceClient;

    /**
     * 요약이 이미 있으면 목표도 저장돼 있어 User Service를 부르지 않는다. 이때 돌려주는 기본값은 쓰이지 않는다.
     * 조회에 실패했거나 값이 비어 있으면 기본 목표를 쓴다.
     */
    public DailyGoals load(UUID userId, LocalDate activityDate) {
        if (summaryRepository.findByUserIdAndActivityDate(userId, activityDate).isPresent()) {
            return DEFAULT_GOALS;
        }

        UserHealthContextResponse.DailyGoal goal = fetch(userId);
        if (goal == null) {
            return DEFAULT_GOALS;
        }
        return new DailyGoals(
                orDefault(goal.stepGoal(), DEFAULT_GOALS.steps()),
                orDefault(goal.activeMinutesGoal(), DEFAULT_GOALS.activeMinutes()),
                orDefault(goal.activeCaloriesGoal(), DEFAULT_GOALS.activeCalories()));
    }

    private UserHealthContextResponse.DailyGoal fetch(UUID userId) {
        try {
            return userServiceClient.getHealthContext(userId).dailyGoal();
        } catch (Exception e) {
            log.warn("User Service health-context 조회 실패, 기본값 사용. userId={}", userId, e);
            return null;
        }
    }

    private static int orDefault(Integer value, int defaultValue) {
        return value != null ? value : defaultValue;
    }
}
