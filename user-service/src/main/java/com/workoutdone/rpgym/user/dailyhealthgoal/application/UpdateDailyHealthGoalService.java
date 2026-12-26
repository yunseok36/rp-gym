package com.workoutdone.rpgym.user.dailyhealthgoal.application;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoal;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoalErrorCode;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class UpdateDailyHealthGoalService {

    private final DailyHealthGoalRepository dailyHealthGoalRepository;

    public GetDailyHealthGoalResult updateDailyHealthGoal(UpdateDailyHealthGoalCommand command) {
        DailyHealthGoal dailyHealthGoal = dailyHealthGoalRepository.findByUserIdAndDeletedAtIsNull(command.getUserId())
                .orElseThrow(() -> new BaseException(DailyHealthGoalErrorCode.DAILY_GOAL_NOT_FOUND));

        dailyHealthGoal.change(command.getStepGoal(), command.getActiveMinutesGoal(), command.getActiveCaloriesGoal());

        // updatedAt은 UPDATE가 실행될 때 갱신되므로, 응답에 최신 값을 담으려고 즉시 flush한다.
        // 동시에 수정했다면 버전이 맞지 않아 여기서 예외가 나고 409 CONFLICT로 응답한다.
        return GetDailyHealthGoalResult.from(dailyHealthGoalRepository.saveAndFlush(dailyHealthGoal));
    }
}
