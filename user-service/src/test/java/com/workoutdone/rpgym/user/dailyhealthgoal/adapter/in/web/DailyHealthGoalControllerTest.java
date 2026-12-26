package com.workoutdone.rpgym.user.dailyhealthgoal.adapter.in.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.user.dailyhealthgoal.adapter.in.web.dto.ReqRegisterDailyHealthGoalDto;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.GetDailyHealthGoalResult;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.GetDailyHealthGoalService;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.RegisterDailyHealthGoalCommand;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.RegisterDailyHealthGoalResult;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.RegisterDailyHealthGoalService;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.UpdateDailyHealthGoalCommand;
import com.workoutdone.rpgym.user.dailyhealthgoal.application.UpdateDailyHealthGoalService;
import com.workoutdone.rpgym.user.dailyhealthgoal.domain.DailyHealthGoalErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DailyHealthGoalController.class)
class DailyHealthGoalControllerTest {

    private static final String REGISTER_URL = "/api/v1/daily-goals/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RegisterDailyHealthGoalService registerDailyHealthGoalService;

    @MockitoBean
    private GetDailyHealthGoalService getDailyHealthGoalService;

    @MockitoBean
    private UpdateDailyHealthGoalService updateDailyHealthGoalService;

    private ReqRegisterDailyHealthGoalDto validRequest() {
        return ReqRegisterDailyHealthGoalDto.builder()
                .stepGoal(5000)
                .activeMinutesGoal(60)
                .activeCaloriesGoal(500)
                .build();
    }

    @Test
    @DisplayName("USER role이고 정상 요청이면 201과 함께 일일 목표 정보를 반환한다")
    void registerDailyHealthGoal_success() throws Exception {
        RegisterDailyHealthGoalResult result = RegisterDailyHealthGoalResult.builder()
                .id(UUID.randomUUID())
                .stepGoal(5000)
                .activeMinutesGoal(60)
                .activeCaloriesGoal(500)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        given(registerDailyHealthGoalService.registerDailyHealthGoal(any())).willReturn(result);

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stepGoal").value(5000))
                .andExpect(jsonPath("$.activeMinutesGoal").value(60))
                .andExpect(jsonPath("$.activeCaloriesGoal").value(500));
    }

    @Test
    @DisplayName("필드를 생략하면 해당 값이 null인 채로 Command에 전달된다")
    void registerDailyHealthGoal_omittedFieldsPassedAsNullToCommand() throws Exception {
        RegisterDailyHealthGoalResult result = RegisterDailyHealthGoalResult.builder()
                .id(UUID.randomUUID())
                .stepGoal(3000)
                .activeMinutesGoal(30)
                .activeCaloriesGoal(300)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        given(registerDailyHealthGoalService.registerDailyHealthGoal(any())).willReturn(result);

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<RegisterDailyHealthGoalCommand> captor = ArgumentCaptor.forClass(RegisterDailyHealthGoalCommand.class);
        verify(registerDailyHealthGoalService).registerDailyHealthGoal(captor.capture());
        RegisterDailyHealthGoalCommand command = captor.getValue();

        assertThat(command.getStepGoal()).isNull();
        assertThat(command.getActiveMinutesGoal()).isNull();
        assertThat(command.getActiveCaloriesGoal()).isNull();
    }

    @Test
    @DisplayName("X-User-Role이 ADMIN이면 403 FORBIDDEN을 반환한다")
    void registerDailyHealthGoal_adminForbidden() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("X-User-Role이 USER가 아니면 403 FORBIDDEN을 반환한다")
    void registerDailyHealthGoal_disallowedRole() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "GUEST")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("X-User-Id/X-User-Role 헤더가 둘 다 없으면 401 UNAUTHORIZED를 반환한다")
    void registerDailyHealthGoal_noHeaders() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("X-User-Role 헤더만 없으면 401 UNAUTHORIZED를 반환한다")
    void registerDailyHealthGoal_missingRoleHeader() throws Exception {
        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("stepGoal이 음수면 400 INVALID_INPUT을 반환한다")
    void registerDailyHealthGoal_negativeStepGoal() throws Exception {
        ReqRegisterDailyHealthGoalDto request = ReqRegisterDailyHealthGoalDto.builder()
                .stepGoal(-1)
                .build();

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("activeMinutesGoal이 음수면 400 INVALID_INPUT을 반환한다")
    void registerDailyHealthGoal_negativeActiveMinutesGoal() throws Exception {
        ReqRegisterDailyHealthGoalDto request = ReqRegisterDailyHealthGoalDto.builder()
                .activeMinutesGoal(-1)
                .build();

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("activeCaloriesGoal이 음수면 400 INVALID_INPUT을 반환한다")
    void registerDailyHealthGoal_negativeActiveCaloriesGoal() throws Exception {
        ReqRegisterDailyHealthGoalDto request = ReqRegisterDailyHealthGoalDto.builder()
                .activeCaloriesGoal(-1)
                .build();

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("이미 등록된 일일 목표가 있으면 409 DAILY_GOAL_ALREADY_EXISTS를 반환한다")
    void registerDailyHealthGoal_alreadyExists() throws Exception {
        given(registerDailyHealthGoalService.registerDailyHealthGoal(any()))
                .willThrow(new BaseException(DailyHealthGoalErrorCode.DAILY_GOAL_ALREADY_EXISTS));

        mockMvc.perform(post(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DAILY_GOAL_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("USER role이고 등록된 목표가 있으면 200과 함께 일일 목표 정보를 반환한다")
    void getDailyHealthGoal_success() throws Exception {
        GetDailyHealthGoalResult result = GetDailyHealthGoalResult.builder()
                .id(UUID.randomUUID())
                .stepGoal(5000)
                .activeMinutesGoal(60)
                .activeCaloriesGoal(500)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        given(getDailyHealthGoalService.getDailyHealthGoal(any())).willReturn(result);

        mockMvc.perform(get(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stepGoal").value(5000))
                .andExpect(jsonPath("$.activeMinutesGoal").value(60))
                .andExpect(jsonPath("$.activeCaloriesGoal").value(500));
    }

    @Test
    @DisplayName("등록된 일일 목표가 없으면 404 DAILY_GOAL_NOT_FOUND를 반환한다")
    void getDailyHealthGoal_notFound() throws Exception {
        given(getDailyHealthGoalService.getDailyHealthGoal(any()))
                .willThrow(new BaseException(DailyHealthGoalErrorCode.DAILY_GOAL_NOT_FOUND));

        mockMvc.perform(get(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DAILY_GOAL_NOT_FOUND"));
    }

    @Test
    @DisplayName("조회 시 X-User-Role이 ADMIN이면 403 FORBIDDEN을 반환한다")
    void getDailyHealthGoal_adminForbidden() throws Exception {
        mockMvc.perform(get(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("조회 시 X-User-Role이 USER가 아니면 403 FORBIDDEN을 반환한다")
    void getDailyHealthGoal_disallowedRole() throws Exception {
        mockMvc.perform(get(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "GUEST"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("조회 시 X-User-Id/X-User-Role 헤더가 둘 다 없으면 401 UNAUTHORIZED를 반환한다")
    void getDailyHealthGoal_noHeaders() throws Exception {
        mockMvc.perform(get(REGISTER_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("조회 시 X-User-Role 헤더만 없으면 401 UNAUTHORIZED를 반환한다")
    void getDailyHealthGoal_missingRoleHeader() throws Exception {
        mockMvc.perform(get(REGISTER_URL)
                        .header("X-User-Id", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private static final String UPDATE_BODY = """
            { "stepGoal": 8000, "activeMinutesGoal": 40, "activeCaloriesGoal": 200 }
            """;

    private ResultActions update(String role, String body) throws Exception {
        return mockMvc.perform(put(REGISTER_URL)
                .header("X-User-Id", UUID.randomUUID().toString())
                .header("X-User-Role", role)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    @DisplayName("목표를 수정하면 200과 함께 바뀐 목표를 반환한다")
    void updateDailyHealthGoal_success() throws Exception {
        given(updateDailyHealthGoalService.updateDailyHealthGoal(any())).willReturn(GetDailyHealthGoalResult.builder()
                .stepGoal(8000).activeMinutesGoal(40).activeCaloriesGoal(200).build());

        update("USER", UPDATE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stepGoal").value(8000));

        ArgumentCaptor<UpdateDailyHealthGoalCommand> captor = ArgumentCaptor.forClass(UpdateDailyHealthGoalCommand.class);
        verify(updateDailyHealthGoalService).updateDailyHealthGoal(captor.capture());
        assertThat(captor.getValue().getStepGoal()).isEqualTo(8000);
        assertThat(captor.getValue().getActiveMinutesGoal()).isEqualTo(40);
        assertThat(captor.getValue().getActiveCaloriesGoal()).isEqualTo(200);
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource({
            "stepGoal, null", "stepGoal, 0", "stepGoal, 50001",
            "activeMinutesGoal, null", "activeMinutesGoal, 0", "activeMinutesGoal, 301",
            "activeCaloriesGoal, null", "activeCaloriesGoal, 0", "activeCaloriesGoal, 3001"
    })
    @DisplayName("수정할 때 값이 없거나 범위를 벗어나면 400 INVALID_INPUT과 해당 항목을 반환한다")
    void updateDailyHealthGoal_invalid(String field, String value) throws Exception {
        update("USER", UPDATE_BODY.replaceAll("(\"" + field + "\": )\\d+", "$1" + value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields[0].field").value(field));
    }

    @Test
    @DisplayName("등록한 목표가 없는데 수정하면 404 DAILY_GOAL_NOT_FOUND를 반환한다")
    void updateDailyHealthGoal_notRegistered() throws Exception {
        given(updateDailyHealthGoalService.updateDailyHealthGoal(any()))
                .willThrow(new BaseException(DailyHealthGoalErrorCode.DAILY_GOAL_NOT_FOUND));

        update("USER", UPDATE_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DAILY_GOAL_NOT_FOUND"));
    }

    @Test
    @DisplayName("동시에 수정해 버전이 맞지 않으면 409 CONFLICT를 반환한다")
    void updateDailyHealthGoal_conflict() throws Exception {
        given(updateDailyHealthGoalService.updateDailyHealthGoal(any()))
                .willThrow(new ObjectOptimisticLockingFailureException("DailyHealthGoal", UUID.randomUUID()));

        update("USER", UPDATE_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    @DisplayName("ADMIN은 목표를 수정할 수 없다")
    void updateDailyHealthGoal_adminForbidden() throws Exception {
        update("ADMIN", UPDATE_BODY).andExpect(status().isForbidden());
    }
}
