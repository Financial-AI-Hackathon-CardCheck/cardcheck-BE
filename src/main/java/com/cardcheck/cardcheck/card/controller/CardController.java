package com.cardcheck.cardcheck.card.controller;

import com.cardcheck.cardcheck.card.dto.CardResponse;
import com.cardcheck.cardcheck.card.dto.ConnectCardRequest;
import com.cardcheck.cardcheck.card.dto.ConnectCardResponse;
import com.cardcheck.cardcheck.card.dto.SyncResultResponse;
import com.cardcheck.cardcheck.card.dto.TransactionResponse;
import com.cardcheck.cardcheck.card.service.CardService;
import com.cardcheck.cardcheck.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 인증된 사용자만 호출 가능 (SecurityConfig에서 /auth/* 외 전부 인증 필요로 설정되어 있음). */
@RestController
@RequestMapping("/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @PostMapping("/connect")
    public ApiResponse<ConnectCardResponse> connect(@AuthenticationPrincipal Long userId,
                                                      @Valid @RequestBody ConnectCardRequest request) {
        ConnectCardResponse response = cardService.connect(userId, request);
        return ApiResponse.success(response, "카드가 연동되었습니다.");
    }

    @GetMapping
    public ApiResponse<List<CardResponse>> getCards(@AuthenticationPrincipal Long userId,
                                                      @RequestParam(defaultValue = "false") boolean includeHidden) {
        return ApiResponse.success(cardService.getCards(userId, includeHidden));
    }

    @PatchMapping("/{cardId}/hide")
    public ApiResponse<CardResponse> hide(@AuthenticationPrincipal Long userId, @PathVariable Long cardId) {
        return ApiResponse.success(cardService.hide(userId, cardId), "카드를 숨겼습니다.");
    }

    @PatchMapping("/{cardId}/show")
    public ApiResponse<CardResponse> show(@AuthenticationPrincipal Long userId, @PathVariable Long cardId) {
        return ApiResponse.success(cardService.show(userId, cardId), "카드를 다시 표시합니다.");
    }

    @PostMapping("/{cardId}/sync")
    public ApiResponse<SyncResultResponse> sync(@AuthenticationPrincipal Long userId,
                                                 @PathVariable Long cardId) {
        SyncResultResponse response = cardService.sync(userId, cardId);
        return ApiResponse.success(response, "거래내역 동기화가 완료되었습니다.");
    }

    @GetMapping("/{cardId}/transactions")
    public ApiResponse<List<TransactionResponse>> getTransactions(@AuthenticationPrincipal Long userId,
                                                                    @PathVariable Long cardId) {
        return ApiResponse.success(cardService.getTransactions(userId, cardId));
    }
}
