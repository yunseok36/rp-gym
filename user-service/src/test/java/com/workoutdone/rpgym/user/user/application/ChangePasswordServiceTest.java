package com.workoutdone.rpgym.user.user.application;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.user.user.adapter.out.redis.RefreshTokenStore;
import com.workoutdone.rpgym.user.user.domain.User;
import com.workoutdone.rpgym.user.user.domain.UserErrorCode;
import com.workoutdone.rpgym.user.user.domain.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ChangePasswordServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @InjectMocks
    private ChangePasswordService changePasswordService;

    private User givenUser() {
        User user = User.create("healthuser@example.com", "encoded-current", "헬스퀘스트유저", null);
        ReflectionTestUtils.setField(user, "id", USER_ID);
        given(userRepository.findByIdAndDeletedAtIsNull(USER_ID)).willReturn(Optional.of(user));
        return user;
    }

    private void changePassword() {
        changePasswordService.changePassword(ChangePasswordCommand.builder()
                .userId(USER_ID).currentPassword("myPassw0rd!").newPassword("newPassw0rd!").build());
    }

    private void assertFailsWith(UserErrorCode errorCode) {
        assertThatThrownBy(this::changePassword)
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> assertThat(((BaseException) ex).getErrorCode()).isEqualTo(errorCode));
        verifyNoInteractions(refreshTokenStore);
    }

    @Test
    @DisplayName("현재 비밀번호가 맞으면 DB에 반영한 뒤 모든 Refresh Token을 폐기한다")
    void change_success() {
        User user = givenUser();
        given(passwordEncoder.matches("myPassw0rd!", "encoded-current")).willReturn(true);
        given(passwordEncoder.encode("newPassw0rd!")).willReturn("encoded-new");

        changePassword();

        assertThat(user.getPassword()).isEqualTo("encoded-new");
        InOrder order = inOrder(userRepository, refreshTokenStore);
        order.verify(userRepository).saveAndFlush(user);
        order.verify(refreshTokenStore).deleteAllByUserId(USER_ID);
    }

    @Test
    @DisplayName("현재 비밀번호가 다르면 바꾸지 않고 토큰도 폐기하지 않는다")
    void change_wrongCurrentPassword() {
        User user = givenUser();
        given(passwordEncoder.matches("myPassw0rd!", "encoded-current")).willReturn(false);

        assertFailsWith(UserErrorCode.CURRENT_PASSWORD_MISMATCH);
        assertThat(user.getPassword()).isEqualTo("encoded-current");
    }

    @Test
    @DisplayName("없거나 탈퇴한 사용자면 USER_NOT_FOUND 예외를 던진다")
    void change_userNotFound() {
        given(userRepository.findByIdAndDeletedAtIsNull(USER_ID)).willReturn(Optional.empty());

        assertFailsWith(UserErrorCode.USER_NOT_FOUND);
    }
}
