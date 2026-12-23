package com.workoutdone.rpgym.health.workout.exception;

import com.workoutdone.rpgym.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum WorkoutErrorCode implements ErrorCode {

    WORKOUT_NOT_FOUND("WORKOUT_NOT_FOUND", HttpStatus.NOT_FOUND, "운동을 찾을 수 없습니다."),
    WORKOUT_CLOSED("WORKOUT_CLOSED", HttpStatus.CONFLICT, "오늘 입력한 운동만 수정하거나 삭제할 수 있습니다."),
    DEVICE_DATA_EXISTS("DEVICE_DATA_EXISTS", HttpStatus.CONFLICT, "오늘은 기기에서 받은 기록이 있어 운동을 직접 입력하거나 바꿀 수 없습니다."),
    WORKOUT_ID_CONFLICT("WORKOUT_ID_CONFLICT", HttpStatus.CONFLICT, "이미 사용 중인 운동 ID입니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
