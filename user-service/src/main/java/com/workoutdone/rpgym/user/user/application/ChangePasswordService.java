package com.workoutdone.rpgym.user.user.application;

import com.workoutdone.rpgym.common.exception.BaseException;
import com.workoutdone.rpgym.user.user.adapter.out.redis.RefreshTokenStore;
import com.workoutdone.rpgym.user.user.domain.User;
import com.workoutdone.rpgym.user.user.domain.UserErrorCode;
import com.workoutdone.rpgym.user.user.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ChangePasswordService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenStore refreshTokenStore;

    /** 비밀번호를 바꾸고 모든 기기의 Refresh Token을 폐기한다. */
    public void changePassword(ChangePasswordCommand command) {
        User user = userRepository.findByIdAndDeletedAtIsNull(command.getUserId())
                .orElseThrow(() -> new BaseException(UserErrorCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(command.getCurrentPassword(), user.getPassword())) {
            throw new BaseException(UserErrorCode.CURRENT_PASSWORD_MISMATCH);
        }

        user.changePassword(passwordEncoder.encode(command.getNewPassword()));
        // DB에서 실패할 일(동시 수정 등)은 토큰을 폐기하기 전에 드러나게 한다
        userRepository.saveAndFlush(user);

        // 탈퇴와 달리 커밋하기 전에 폐기한다. 여기서 실패하면 비밀번호 변경도 취소된다.
        // 커밋한 뒤에 하면, 실패했을 때 비밀번호는 바뀌었는데 다른 기기의 로그인이 남는다.
        refreshTokenStore.deleteAllByUserId(user.getId());
    }
}
