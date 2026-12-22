package com.workoutdone.rpgym.health.summary.adapter.in.web;

import com.workoutdone.rpgym.health.config.CommonExceptionHandlerConfig;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryQueryUseCase;
import com.workoutdone.rpgym.health.summary.application.HealthSummaryView;
import com.workoutdone.rpgym.health.summary.application.WeeklyHealthSummaryView;
import com.workoutdone.rpgym.health.summary.domain.MetricType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthSummaryController.class)
@Import(CommonExceptionHandlerConfig.class)
class HealthSummaryControllerTest {

    private static final String URL = "/api/v1/health-summary/today";
    private static final String WEEKLY_URL = "/api/v1/health-summary/weekly";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    HealthSummaryQueryUseCase healthSummaryQueryUseCase;

    private final UUID userId = UUID.randomUUID();

    @Test
    @DisplayName("GET /today — 달성률을 약속한 JSON 모양으로 응답한다")
    void getToday_returnsSummary() throws Exception {
        given(healthSummaryQueryUseCase.getToday(userId)).willReturn(new HealthSummaryView(
                TODAY, Instant.parse("2026-12-22T09:30:00Z"), false,
                List.of(new HealthSummaryView.Metric(
                        MetricType.STEPS, new BigDecimal("5000.00"), new BigDecimal("3100.00"),
                        new BigDecimal("1900.00"), "steps", 62, false))));

        mockMvc.perform(get(URL).header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "activityDate": "2026-12-22",
                          "lastSyncedAt": "2026-12-22T09:30:00Z",
                          "allGoalsAchieved": false,
                          "metrics": [
                            { "type": "STEPS", "target": 5000, "achieved": 3100, "shortage": 1900,
                              "unit": "steps", "rate": 62, "isAchieved": false }
                          ]
                        }
                        """, true));
    }

    @Test
    @DisplayName("GET /today — 동기화 기록이 없어도 200 + 빈 metrics")
    void getToday_noSync_returnsEmptyMetrics() throws Exception {
        given(healthSummaryQueryUseCase.getToday(userId)).willReturn(HealthSummaryView.empty(TODAY));

        mockMvc.perform(get(URL).header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "activityDate": "2026-12-22",
                          "lastSyncedAt": null,
                          "allGoalsAchieved": false,
                          "metrics": []
                        }
                        """, true));
    }

    @Test
    @DisplayName("X-User-Id 헤더가 없으면 401 UNAUTHORIZED")
    void missingUserId_returns401() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("X-User-Id가 UUID가 아니면 401 UNAUTHORIZED")
    void invalidUserId_returns401() throws Exception {
        mockMvc.perform(get(URL).header("X-User-Id", "not-a-uuid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("GET /weekly — 날짜별 달성률과 달성한 날 수를 약속한 JSON 모양으로 응답한다")
    void getWeekly_returnsDays() throws Exception {
        LocalDate yesterday = TODAY.minusDays(1);
        given(healthSummaryQueryUseCase.getWeekly(userId)).willReturn(new WeeklyHealthSummaryView(
                yesterday, TODAY,
                List.of(
                        HealthSummaryView.empty(yesterday),
                        new HealthSummaryView(TODAY, Instant.parse("2026-12-22T09:30:00Z"), true,
                                List.of(new HealthSummaryView.Metric(
                                        MetricType.STEPS, new BigDecimal("5000.00"), new BigDecimal("5200.00"),
                                        new BigDecimal("0.00"), "steps", 100, true))))));

        mockMvc.perform(get(WEEKLY_URL).header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "from": "2026-12-21",
                          "to": "2026-12-22",
                          "achievedDays": 1,
                          "days": [
                            { "activityDate": "2026-12-21", "lastSyncedAt": null,
                              "allGoalsAchieved": false, "metrics": [] },
                            { "activityDate": "2026-12-22", "lastSyncedAt": "2026-12-22T09:30:00Z",
                              "allGoalsAchieved": true,
                              "metrics": [
                                { "type": "STEPS", "target": 5000, "achieved": 5200, "shortage": 0,
                                  "unit": "steps", "rate": 100, "isAchieved": true }
                              ] }
                          ]
                        }
                        """, true));
    }

    @Test
    @DisplayName("GET /weekly — X-User-Id가 없거나 UUID가 아니면 401 UNAUTHORIZED")
    void getWeekly_invalidUserId_returns401() throws Exception {
        mockMvc.perform(get(WEEKLY_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get(WEEKLY_URL).header("X-User-Id", "not-a-uuid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
