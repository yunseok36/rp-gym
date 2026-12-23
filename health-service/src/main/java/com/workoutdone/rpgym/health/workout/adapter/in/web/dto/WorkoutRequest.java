package com.workoutdone.rpgym.health.workout.adapter.in.web.dto;

import com.workoutdone.rpgym.health.workout.application.RegisterWorkoutCommand;
import com.workoutdone.rpgym.health.workout.domain.WorkoutType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

/** 운동 한 건 입력. 걸음 수와 칼로리는 비우면 0이다. 상한은 잘못 입력한 값을 거르기 위한 것이다. */
public record WorkoutRequest(

        @NotNull(message = "운동 ID는 필수입니다.")
        UUID workoutId,

        @NotNull(message = "운동 종류는 필수입니다.")
        WorkoutType type,

        @NotNull(message = "운동 시간은 필수입니다.")
        @Min(value = 1, message = "운동 시간은 1분 이상이어야 합니다.")
        @Max(value = 600, message = "운동 시간은 600분 이하여야 합니다.")
        Integer activeMinutes,

        @PositiveOrZero(message = "0 이상이어야 합니다.")
        @Max(value = 100_000, message = "걸음 수는 100,000 이하여야 합니다.")
        Integer steps,

        @PositiveOrZero(message = "0 이상이어야 합니다.")
        @Max(value = 10_000, message = "칼로리는 10,000 이하여야 합니다.")
        Integer activeCalories
) {
    public RegisterWorkoutCommand toCommand(UUID userId) {
        return new RegisterWorkoutCommand(userId, workoutId, type, activeMinutes,
                steps == null ? 0 : steps,
                activeCalories == null ? 0 : activeCalories);
    }
}
