package com.cardcheck.cardcheck.benefit.controller;

import com.cardcheck.cardcheck.benefit.dto.CardProductResponse;
import com.cardcheck.cardcheck.benefit.dto.CategoryBenefitResponse;
import com.cardcheck.cardcheck.benefit.service.BenefitService;
import com.cardcheck.cardcheck.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 인증된 사용자가 카드 혜택 목록을 조회하는 API. */
@RestController
@RequestMapping("/benefits")
@RequiredArgsConstructor
public class BenefitController {

    private final BenefitService benefitService;

    @GetMapping
    public ApiResponse<List<CardProductResponse>> getAll() {
        return ApiResponse.success(benefitService.getAll());
    }

    @GetMapping("/category/{category}")
    public ApiResponse<List<CategoryBenefitResponse>> getByCategory(@PathVariable String category) {
        return ApiResponse.success(benefitService.getByCategory(category));
    }
}
