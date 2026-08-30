package com.cardcheck.cardcheck.auth.service;

import com.cardcheck.cardcheck.auth.dto.LoginRequest;
import com.cardcheck.cardcheck.auth.dto.RefreshRequest;
import com.cardcheck.cardcheck.auth.dto.RegisterRequest;
import com.cardcheck.cardcheck.auth.dto.RegisterResponse;
import com.cardcheck.cardcheck.auth.dto.TokenResponse;
import com.cardcheck.cardcheck.auth.entity.RefreshToken;
import com.cardcheck.cardcheck.auth.exception.DuplicateEmailException;
import com.cardcheck.cardcheck.auth.exception.InvalidCredentialsException;
import com.cardcheck.cardcheck.auth.exception.InvalidTokenException;
import com.cardcheck.cardcheck.auth.repository.RefreshTokenRepository;
import com.cardcheck.cardcheck.config.JwtProperties;
import com.cardcheck.cardcheck.config.JwtTokenProvider;
import com.cardcheck.cardcheck.user.entity.User;
import com.cardcheck.cardcheck.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateEmailException(request.email());
        }

        User user = User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .name(request.name())
                .build();

        User saved = userRepository.save(user);
        return RegisterResponse.from(saved);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        return issueTokens(user);
    }

    /**
     * Refresh Token 검증 후 Access Token과 Refresh Token을 모두 새로 발급한다 (Refresh Token Rotation).
     * 재사용 공격(탈취된 refresh token 재사용) 탐지 가능성을 높이기 위해 매 재발급마다
     * DB에 저장된 토큰 값을 새 값으로 교체한다.
     */
    @Transactional
    public TokenResponse refresh(RefreshRequest request) {
        String requestToken = request.refreshToken();

        if (!jwtTokenProvider.validateToken(requestToken) || !jwtTokenProvider.isRefreshToken(requestToken)) {
            throw new InvalidTokenException();
        }

        Long userId = jwtTokenProvider.getUserId(requestToken);

        RefreshToken savedToken = refreshTokenRepository.findByUserId(userId)
                .orElseThrow(InvalidTokenException::new);

        if (!savedToken.getToken().equals(requestToken) || savedToken.isExpired()) {
            throw new InvalidTokenException();
        }

        User user = userRepository.findById(userId)
                .orElseThrow(InvalidTokenException::new);

        return issueTokens(user);
    }

    @Transactional
    public void logout(Long userId) {
        refreshTokenRepository.deleteByUserId(userId);
    }

    private TokenResponse issueTokens(User user) {
        String accessToken = jwtTokenProvider.createAccessToken(user.getId(), user.getEmail());
        String refreshToken = jwtTokenProvider.createRefreshToken(user.getId(), user.getEmail());

        LocalDateTime expiryDate = LocalDateTime.ofInstant(
                Instant.now().plusMillis(jwtProperties.refreshTokenExpiration()),
                ZoneId.systemDefault());

        refreshTokenRepository.findByUserId(user.getId())
                .ifPresentOrElse(
                        existing -> existing.update(refreshToken, expiryDate),
                        () -> refreshTokenRepository.save(
                                RefreshToken.builder()
                                        .userId(user.getId())
                                        .token(refreshToken)
                                        .expiryDate(expiryDate)
                                        .build())
                );

        return TokenResponse.of(accessToken, refreshToken);
    }
}
