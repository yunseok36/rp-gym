package com.workoutdone.rpgym.user.user.adapter.in.web;

import com.workoutdone.rpgym.user.user.adapter.out.redis.RefreshTokenStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Refresh Token을 담는 쿠키. 화면에 악성 스크립트가 들어와도 읽을 수 없도록 응답 본문에는 넣지 않는다.
 */
@Component
public class RefreshTokenCookie {

    static final String NAME = "refreshToken";
    // 재발급, 로그아웃, 탈퇴가 있는 경로에만 보낸다
    private static final String PATH = "/api/v1/users";

    private final boolean secure;

    public RefreshTokenCookie(@Value("${auth.refresh-cookie.secure}") boolean secure) {
        this.secure = secure;
    }

    String issue(String refreshToken) {
        return build(refreshToken, RefreshTokenStore.TTL);
    }

    /** 브라우저에 저장된 쿠키를 지우게 한다. */
    String expire() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                // 다른 사이트에서 보낸 요청에는 쿠키가 붙지 않아 CSRF를 막는다
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
