package com.workoutdone.rpgym.user.dailyhealthgoal.application;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoal;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoalErrorCode;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UpdateDailyHealthGoalServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private DailyHealthGoalRepository dailyHealthGoalRepository;

    @InjectMocks
    private UpdateDailyHealthGoalService updateDailyHealthGoalService;

    private UpdateDailyHealthGoalCommand command() {
        return UpdateDailyHealthGoalCommand.builder()
                .userId(USER_ID).stepGoal(8000).activeMinutesGoal(40).activeCaloriesGoal(200).build();
    }

    @Test
    @DisplayName("등록한 목표를 새 값으로 바꾸고 바뀐 목표를 반환한다")
    void update_success() {
        DailyHealthGoal goal = DailyHealthGoal.create(USER_ID, 5000, 60, 300);
        given(dailyHealthGoalRepository.findByUserIdAndDeletedAtIsNull(USER_ID)).willReturn(Optional.of(goal));
        given(dailyHealthGoalRepository.saveAndFlush(goal)).willReturn(goal);

        GetDailyHealthGoalResult result = updateDailyHealthGoalService.updateDailyHealthGoal(command());

        assertThat(result.getStepGoal()).isEqualTo(8000);
        assertThat(result.getActiveMinutesGoal()).isEqualTo(40);
        assertThat(result.getActiveCaloriesGoal()).isEqualTo(200);
    }

    @Test
    @DisplayName("등록한 목표가 없으면 새로 만들지 않고 DAILY_GOAL_NOT_FOUND 예외를 던진다")
    void update_notRegistered() {
        given(dailyHealthGoalRepository.findByUserIdAndDeletedAtIsNull(USER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> updateDailyHealthGoalService.updateDailyHealthGoal(command()))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode()).isEqualTo(DailyHealthGoalErrorCode.DAILY_GOAL_NOT_FOUND));
        verify(dailyHealthGoalRepository, never()).saveAndFlush(any());
    }
}
