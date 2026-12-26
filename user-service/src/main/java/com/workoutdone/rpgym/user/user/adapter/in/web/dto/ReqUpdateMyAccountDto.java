package com.workoutdone.rpgym.user.user.adapter.in.web.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.workoutdone.rpgym.user.jackson.TrimmingStringDeserializer;
import com.workoutdone.rpgym.user.user.application.UpdateMyAccountCommand;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReqUpdateMyAccountDto {

    @JsonDeserialize(using = TrimmingStringDeserializer.class)
    @Size(min = 1, message = "닉네임을 입력해주세요.")
    @Size(max = 50, message = "닉네임은 최대 50자까지 입력 가능합니다.")
    private String nickname;

    @JsonDeserialize(using = TrimmingStringDeserializer.class)
    @Size(max = 100, message = "슬랙 아이디는 최대 100자까지 입력 가능합니다.")
    private String slackId;

    public UpdateMyAccountCommand toCommand(UUID userId) {
        return UpdateMyAccountCommand.builder()
                .userId(userId)
                .nickname(nickname)
                .slackId(slackId)
                .build();
    }
}
