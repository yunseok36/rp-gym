package com.workoutdone.rpgym.health.workout.adapter.in.web;

import com.workoutdone.rpgym.health.workout.adapter.in.web.dto.DailyWorkoutsResponse;
import com.workoutdone.rpgym.health.workout.adapter.in.web.dto.UpdateWorkoutRequest;
import com.workoutdone.rpgym.health.workout.adapter.in.web.dto.WorkoutRequest;
import com.workoutdone.rpgym.health.workout.adapter.in.web.dto.WorkoutResponse;
import com.workoutdone.rpgym.health.workout.application.RegisterWorkoutResult;
import com.workoutdone.rpgym.health.workout.application.WorkoutUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * 운동 직접 입력 API.
 * 인증 주체는 게이트웨이가 넣어주는 X-User-Id 헤더에서 얻는다.
 */
@RestController
@RequestMapping("/api/v1/health-activities/workouts")
@RequiredArgsConstructor
public class WorkoutController {

    private final WorkoutUseCase workoutUseCase;

    /** 운동 한 건 입력. 새로 저장하면 201, 같은 ID로 이미 저장돼 있으면 저장된 내용과 함께 200. */
    @PostMapping
    public ResponseEntity<WorkoutResponse> register(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody WorkoutRequest request
    ) {
        RegisterWorkoutResult result = workoutUseCase.register(request.toCommand(userId));
        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(WorkoutResponse.from(result.workout()));
    }

    /** 오늘 입력한 운동 수정. */
    @PutMapping("/{workoutId}")
    public ResponseEntity<WorkoutResponse> update(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID workoutId,
            @Valid @RequestBody UpdateWorkoutRequest request
    ) {
        return ResponseEntity.ok(
                WorkoutResponse.from(workoutUseCase.update(request.toCommand(userId, workoutId))));
    }

    /** 오늘 입력한 운동 삭제. */
    @DeleteMapping("/{workoutId}")
    public ResponseEntity<Void> delete(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID workoutId
    ) {
        workoutUseCase.delete(userId, workoutId);
        return ResponseEntity.noContent().build();
    }

    /** 오늘 직접 입력한 운동 목록. 없으면 빈 목록을 준다. */
    @GetMapping("/today")
    public ResponseEntity<DailyWorkoutsResponse> getToday(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(DailyWorkoutsResponse.from(workoutUseCase.getToday(userId)));
    }
}
