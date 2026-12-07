package com.app.erp.config;

import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CookieUtil {

    private final long refreshTokenValidity;

    public CookieUtil(@Value("${jwt.refresh-token-validity}") long refreshTokenValidity) {
        this.refreshTokenValidity = refreshTokenValidity;
    }

    /**
     * Creates a refresh token cookie with the given value
     * @param value The refresh token value
     * @return Configured cookie
     */
    public Cookie createRefreshTokenCookie(String value) {
        Cookie cookie = new Cookie("refreshToken", value);
        cookie.setHttpOnly(true);
        cookie.setSecure(false); // TODO: Set to true in production with HTTPS
        cookie.setPath("/");
        cookie.setMaxAge((int) (refreshTokenValidity / 1000)); // Convert ms to seconds
        return cookie;
    }

    /**
     * Creates an expired refresh token cookie for logout
     * @return Expired cookie
     */
    public Cookie createExpiredRefreshTokenCookie() {
        Cookie cookie = new Cookie("refreshToken", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(false); // TODO: Set to true in production with HTTPS
        cookie.setPath("/");
        cookie.setMaxAge(0);
        return cookie;
    }
}
