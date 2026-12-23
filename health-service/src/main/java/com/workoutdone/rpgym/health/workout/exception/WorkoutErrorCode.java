package com.workoutdone.rpgym.health.workout.exception;

import com.workoutdone.rpgym.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum WorkoutErrorCode implements ErrorCode {

    DEVICE_DATA_EXISTS("DEVICE_DATA_EXISTS", HttpStatus.CONFLICT, "오늘은 기기에서 받은 기록이 있어 직접 입력할 수 없습니다."),
    WORKOUT_ID_CONFLICT("WORKOUT_ID_CONFLICT", HttpStatus.CONFLICT, "이미 사용 중인 운동 ID입니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
