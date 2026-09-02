package com.cardcheck.cardcheck.admin.controller;

import com.cardcheck.cardcheck.admin.dto.ReclassifyResultResponse;
import com.cardcheck.cardcheck.admin.service.AdminTransactionService;
import com.cardcheck.cardcheck.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내부 운영/개발용 관리 API.
 * 현재는 인증된 사용자면 누구나 호출 가능하다 (별도 관리자 권한 체계는 아직 없음).
 * 운영 반영 전에는 관리자 전용 인가(예: ROLE_ADMIN)를 추가해야 한다.
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminTransactionService adminTransactionService;

    @PostMapping("/transactions/reclassify")
    public ApiResponse<ReclassifyResultResponse> reclassifyTransactions() {
        ReclassifyResultResponse response = adminTransactionService.reclassifyAllTransactions();
        return ApiResponse.success(response, "전체 거래내역을 재분류했습니다.");
    }
}
