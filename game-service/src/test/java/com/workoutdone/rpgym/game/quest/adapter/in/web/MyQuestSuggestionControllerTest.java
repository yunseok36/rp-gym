package com.workoutdone.rpgym.game.quest.adapter.in.web;

import com.workoutdone.rpgym.common.exception.GlobalExceptionHandler;
import com.workoutdone.rpgym.game.exception.GameExceptionHandler;
import com.workoutdone.rpgym.game.quest.application.QuestSuggestionAcceptService;
import com.workoutdone.rpgym.game.quest.application.QuestSuggestionQueryService;
import com.workoutdone.rpgym.game.quest.application.QuestSuggestionView;
import com.workoutdone.rpgym.game.quest.application.QuestView;
import com.workoutdone.rpgym.game.quest.application.SuggestionDecision;
import com.workoutdone.rpgym.game.quest.domain.Metric;
import com.workoutdone.rpgym.game.quest.domain.QuestStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 오류 코드별 상태는 {@link QuestSuggestionControllerTest}가 본다. 두 컨트롤러가 같은 변환을 쓴다. */
@WebMvcTest(MyQuestSuggestionController.class)
@Import({GameExceptionHandler.class, GlobalExceptionHandler.class})
class MyQuestSuggestionControllerTest {

    private static final String URL = "/api/v1/games/quest-suggestions";
    private static final UUID SUGGESTION_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-23T03:30:00Z");

    @Autowired MockMvc mockMvc;
    @MockitoBean QuestSuggestionQueryService queryService;
    @MockitoBean QuestSuggestionAcceptService acceptService;

    @Test
    @DisplayName("GET — 수락할 수 있는 제안 목록을 준다")
    void returnsSuggestions() throws Exception {
        given(queryService.findAcceptable(USER_ID)).willReturn(List.of(
                new QuestSuggestionView(SUGGESTION_ID, "1,500보 더 걷기", Metric.STEPS, 1500, EXPIRES_AT)));

        mockMvc.perform(get(URL).header("X-User-Id", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions.length()").value(1))
                .andExpect(jsonPath("$.suggestions[0].suggestionId").value(SUGGESTION_ID.toString()))
                .andExpect(jsonPath("$.suggestions[0].title").value("1,500보 더 걷기"))
                .andExpect(jsonPath("$.suggestions[0].metric").value("STEPS"))
                .andExpect(jsonPath("$.suggestions[0].targetValue").value(1500))
                .andExpect(jsonPath("$.suggestions[0].expiresAt").value("2026-12-23T03:30:00Z"));
    }

    @Test
    @DisplayName("GET — 제안이 없으면 200과 빈 목록")
    void returnsEmptyList() throws Exception {
        given(queryService.findAcceptable(USER_ID)).willReturn(List.of());

        mockMvc.perform(get(URL).header("X-User-Id", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions").isEmpty());
    }

    @Test
    @DisplayName("사용자 헤더가 없으면 401")
    void missingUser_returns401() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST accept — 201과 만들어진 퀘스트")
    void accept_returns201() throws Exception {
        given(acceptService.accept(SUGGESTION_ID, USER_ID)).willReturn(new SuggestionDecision.Accepted(new QuestView(
                UUID.randomUUID(), "1,500보 더 걷기", Metric.STEPS, 1500, 500, 0, QuestStatus.ACTIVE, 5, EXPIRES_AT)));

        mockMvc.perform(post(URL + "/" + SUGGESTION_ID + "/accept").header("X-User-Id", USER_ID.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.baselineValue").value(500))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST accept — 실패하면 오류 코드를 준다")
    void accept_failure() throws Exception {
        given(acceptService.accept(SUGGESTION_ID, USER_ID))
                .willReturn(new SuggestionDecision.Failed(SuggestionDecision.Reason.QUEST_ALREADY_ACTIVE));

        mockMvc.perform(post(URL + "/" + SUGGESTION_ID + "/accept").header("X-User-Id", USER_ID.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUEST_ALREADY_ACTIVE"));
    }

    @Test
    @DisplayName("POST reject — 204")
    void reject_returns204() throws Exception {
        given(acceptService.reject(SUGGESTION_ID, USER_ID)).willReturn(new SuggestionDecision.Rejected(SUGGESTION_ID));

        mockMvc.perform(post(URL + "/" + SUGGESTION_ID + "/reject").header("X-User-Id", USER_ID.toString()))
                .andExpect(status().isNoContent());
    }
}
