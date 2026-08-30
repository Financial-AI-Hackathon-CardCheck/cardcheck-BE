package com.cardcheck.cardcheck.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * JWT 토큰 생성 / 검증 / 클레임 추출을 담당한다.
 * Access Token과 Refresh Token 모두 동일한 서명 키를 사용하되, 용도를 구분하기 위해
 * "tokenType" 클레임(access/refresh)을 포함시킨다.
 */
@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private static final String CLAIM_TOKEN_TYPE = "tokenType";
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";

    private final JwtProperties jwtProperties;

    private SecretKey key;

    private SecretKey getSigningKey() {
        if (key == null) {
            key = Keys.hmacShaKeyFor(jwtProperties.secret().getBytes());
        }
        return key;
    }

    public String createAccessToken(Long userId, String email) {
        return createToken(userId, email, TOKEN_TYPE_ACCESS, jwtProperties.accessTokenExpiration());
    }

    public String createRefreshToken(Long userId, String email) {
        return createToken(userId, email, TOKEN_TYPE_REFRESH, jwtProperties.refreshTokenExpiration());
    }

    private String createToken(Long userId, String email, String tokenType, long expiration) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim(CLAIM_TOKEN_TYPE, tokenType)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey())
                .compact();
    }

    /** 토큰이 유효하면 true, 만료/변조 등의 경우 false. */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException | io.jsonwebtoken.security.SecurityException
                 | io.jsonwebtoken.MalformedJwtException | io.jsonwebtoken.UnsupportedJwtException
                 | IllegalArgumentException e) {
            return false;
        }
    }

    public boolean isAccessToken(String token) {
        return TOKEN_TYPE_ACCESS.equals(parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class));
    }

    public boolean isRefreshToken(String token) {
        return TOKEN_TYPE_REFRESH.equals(parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class));
    }

    public Long getUserId(String token) {
        return Long.valueOf(parseClaims(token).getSubject());
    }

    public String getEmail(String token) {
        return parseClaims(token).get("email", String.class);
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
