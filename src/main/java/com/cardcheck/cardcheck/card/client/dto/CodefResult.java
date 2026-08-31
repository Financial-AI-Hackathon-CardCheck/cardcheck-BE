package com.cardcheck.cardcheck.card.client.dto;

/**
 * CODEF API 공통 응답의 result 블록.
 * code가 "CF-00000"이면 성공, 그 외에는 실패로 간주한다.
 */
public record CodefResult(
        String code,
        String message,
        String extraMessage
) {
    private static final String SUCCESS_CODE = "CF-00000";

    public boolean isSuccess() {
        return SUCCESS_CODE.equals(code);
    }
}
