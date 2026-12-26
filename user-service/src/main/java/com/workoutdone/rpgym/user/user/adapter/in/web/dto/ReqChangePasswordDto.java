package com.workoutdone.rpgym.user.user.adapter.in.web.dto;

import com.workoutdone.rpgym.user.user.application.ChangePasswordCommand;
import jakarta.validation.constraints.NotBlank;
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
public class ReqChangePasswordDto {

    // 비밀번호는 트리밍하지 않는다. 앞뒤 공백도 사용자가 입력한 비밀번호의 일부다.
    @NotBlank(message = "현재 비밀번호를 입력해주세요.")
    private String currentPassword;

    @NotBlank(message = "새 비밀번호를 입력해주세요.")
    @Size(min = 8, max = 72, message = "비밀번호는 8자 이상 72자 이하로 입력해주세요.")
    private String newPassword;

    public ChangePasswordCommand toCommand(UUID userId) {
        return ChangePasswordCommand.builder()
                .userId(userId)
                .currentPassword(currentPassword)
                .newPassword(newPassword)
                .build();
    }
}
