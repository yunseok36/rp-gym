package com.workoutdone.rpgym.health.summary.adapter.in.web;

import com.workoutdone.rpgym.health.summary.adapter.in.web.dto.HealthSummaryResponse;
import com.workoutdone.rpgym.health.summary.adapter.in.web.dto.WeeklyHealthSummaryResponse;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryQueryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * 목표 달성률 조회 API.
 * 인증 주체는 게이트웨이가 넣어주는 X-User-Id 헤더에서 얻는다.
 */
@RestController
@RequestMapping("/api/v1/health-summary")
@RequiredArgsConstructor
public class HealthSummaryController {

    private final HealthSummaryQueryUseCase healthSummaryQueryUseCase;

    /** 오늘의 목표 달성률 조회. 동기화 기록이 없어도 404가 아니라 200으로 응답한다. */
    @GetMapping("/today")
    public ResponseEntity<HealthSummaryResponse> getToday(
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(
                HealthSummaryResponse.from(healthSummaryQueryUseCase.getToday(userId)));
    }

    /** 오늘을 포함한 최근 7일의 목표 달성률 조회. 기록이 없는 날도 포함해 항상 7일을 응답한다. */
    @GetMapping("/weekly")
    public ResponseEntity<WeeklyHealthSummaryResponse> getWeekly(
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(
                WeeklyHealthSummaryResponse.from(healthSummaryQueryUseCase.getWeekly(userId)));
    }
}
