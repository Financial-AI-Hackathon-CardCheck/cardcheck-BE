package com.cardcheck.cardcheck.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 도메인 전반에서 공통으로 사용하는 에러 코드 정의.
 */
public enum ErrorCode {

    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    ENTITY_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않거나 만료된 토큰입니다. 다시 로그인해주세요."),
    CARD_NOT_FOUND(HttpStatus.NOT_FOUND, "카드 정보를 찾을 수 없습니다."),
    CODEF_API_ERROR(HttpStatus.BAD_GATEWAY, "카드사 데이터 조회 중 오류가 발생했습니다."),
    BENEFIT_PARSING_FAILED(HttpStatus.BAD_GATEWAY, "약관 분석에 실패했습니다. 다시 시도하거나 수동으로 입력해주세요."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    ErrorCode(HttpStatus httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
