package com.cardcheck.cardcheck.recommendation.controller;

import com.cardcheck.cardcheck.common.response.ApiResponse;
import com.cardcheck.cardcheck.recommendation.dto.RecommendationResponse;
import com.cardcheck.cardcheck.recommendation.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 인증된 사용자만 호출 가능 (SecurityConfig에서 /auth/* 외 전부 인증 필요로 설정되어 있음). */
@RestController
@RequestMapping("/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping
    public ApiResponse<RecommendationResponse> recommend(@AuthenticationPrincipal Long userId) {
        return ApiResponse.success(recommendationService.recommend(userId));
    }
}
