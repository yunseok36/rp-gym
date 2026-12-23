package com.workoutdone.rpgym.health.workout.adapter.in.web;

import com.workoutdone.rpgym.health.config.CommonExceptionHandlerConfig;
import com.workoutdone.rpgym.health.workout.application.DailyWorkoutsView;
import com.workoutdone.rpgym.health.workout.application.RegisterWorkoutCommand;
import com.workoutdone.rpgym.health.workout.application.RegisterWorkoutResult;
import com.workoutdone.rpgym.health.workout.application.WorkoutUseCase;
import com.workoutdone.rpgym.health.workout.application.WorkoutView;
import com.workoutdone.rpgym.health.workout.domain.WorkoutType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WorkoutController.class)
@Import(CommonExceptionHandlerConfig.class)
class WorkoutControllerTest {

    private static final String URL = "/api/v1/health-activities/workouts";
    private static final UUID WORKOUT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    WorkoutUseCase workoutUseCase;

    private final UUID userId = UUID.randomUUID();
    private final WorkoutView view = new WorkoutView(
            WORKOUT_ID, LocalDate.of(2026, 12, 23), WorkoutType.RUNNING, 30, 0, 0);

    private ResultActions register(String body) throws Exception {
        return mockMvc.perform(post(URL).header("X-User-Id", userId.toString())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("걸음 수와 칼로리를 비우면 0으로 저장하고 201로 응답한다")
    void register_returns201() throws Exception {
        given(workoutUseCase.register(new RegisterWorkoutCommand(userId, WORKOUT_ID, WorkoutType.RUNNING, 30, 0, 0)))
                .willReturn(new RegisterWorkoutResult(view, true));

        register("""
                {"workoutId":"%s","type":"RUNNING","activeMinutes":30}""".formatted(WORKOUT_ID))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"workoutId":"%s","activityDate":"2026-12-23","type":"RUNNING",
                         "activeMinutes":30,"steps":0,"activeCalories":0}""".formatted(WORKOUT_ID), true));
    }

    @Test
    @DisplayName("이미 저장된 ID면 200으로 응답한다")
    void register_existing_returns200() throws Exception {
        given(workoutUseCase.register(new RegisterWorkoutCommand(userId, WORKOUT_ID, WorkoutType.RUNNING, 30, 0, 0)))
                .willReturn(new RegisterWorkoutResult(view, false));

        register("""
                {"workoutId":"%s","type":"RUNNING","activeMinutes":30}""".formatted(WORKOUT_ID))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "시간={0} 걸음={1} 칼로리={2}")
    @CsvSource({"0,0,0", "601,0,0", "null,0,0", "30,-1,0", "30,100001,0", "30,0,-1", "30,0,10001"})
    @DisplayName("범위를 벗어난 값은 400 INVALID_INPUT")
    void register_outOfRange_returns400(String minutes, String steps, String calories) throws Exception {
        register("""
                {"workoutId":"%s","type":"RUNNING","activeMinutes":%s,"steps":%s,"activeCalories":%s}"""
                .formatted(WORKOUT_ID, minutes, steps, calories))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(workoutUseCase);
    }

    @Test
    @DisplayName("ID가 없거나 모르는 운동 종류면 400")
    void register_missingIdOrUnknownType_returns400() throws Exception {
        register("""
                {"type":"RUNNING","activeMinutes":30}""").andExpect(status().isBadRequest());
        register("""
                {"workoutId":"%s","type":"FLYING","activeMinutes":30}""".formatted(WORKOUT_ID))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(workoutUseCase);
    }

    @Test
    @DisplayName("GET /today — 오늘 목록을 응답한다")
    void getToday_returnsWorkouts() throws Exception {
        given(workoutUseCase.getToday(userId))
                .willReturn(new DailyWorkoutsView(LocalDate.of(2026, 12, 23), List.of(view)));

        mockMvc.perform(get(URL + "/today").header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityDate").value("2026-12-23"))
                .andExpect(jsonPath("$.workouts.length()").value(1))
                .andExpect(jsonPath("$.workouts[0].workoutId").value(WORKOUT_ID.toString()));
    }

    @Test
    @DisplayName("X-User-Id 헤더가 없으면 401")
    void missingUserId_returns401() throws Exception {
        mockMvc.perform(get(URL + "/today")).andExpect(status().isUnauthorized());
    }
}
