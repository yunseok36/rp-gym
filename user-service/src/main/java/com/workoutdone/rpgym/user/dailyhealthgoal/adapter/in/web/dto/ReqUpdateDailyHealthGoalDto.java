package com.workoutdone.rpgym.user.dailyhealthgoal.adapter.in.web.dto;

import com.workoutdone.rpgym.user.dailyhealthgoal.application.UpdateDailyHealthGoalCommand;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReqUpdateDailyHealthGoalDto {

    // 등록과 달리 생략할 수 없다. 기본값으로 채우면 사용자가 정한 목표가 모르게 바뀐다
    @NotNull(message = "목표 걸음 수를 입력해주세요.")
    @Positive(message = "목표 걸음 수는 0보다 커야 합니다.")
    @Max(value = 50000, message = "목표 걸음 수는 50,000보를 초과할 수 없습니다.")
    private Integer stepGoal;

    @NotNull(message = "목표 활동 시간을 입력해주세요.")
    @Positive(message = "목표 활동 시간은 0보다 커야 합니다.")
    @Max(value = 300, message = "목표 활동 시간은 300분을 초과할 수 없습니다.")
    private Integer activeMinutesGoal;

    @NotNull(message = "목표 활동 칼로리를 입력해주세요.")
    @Positive(message = "목표 활동 칼로리는 0보다 커야 합니다.")
    @Max(value = 3000, message = "목표 활동 칼로리는 3,000kcal를 초과할 수 없습니다.")
    private Integer activeCaloriesGoal;

    public UpdateDailyHealthGoalCommand toCommand(UUID userId) {
        return UpdateDailyHealthGoalCommand.builder()
                .userId(userId)
                .stepGoal(stepGoal)
                .activeMinutesGoal(activeMinutesGoal)
                .activeCaloriesGoal(activeCaloriesGoal)
                .build();
    }
}
