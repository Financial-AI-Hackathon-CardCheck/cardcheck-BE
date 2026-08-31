package com.cardcheck.cardcheck.card.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * CODEF API 호출/응답 처리 중 발생하는 모든 예외 (네트워크 오류, 인증 실패, 카드사 응답 오류 코드 등).
 */
public class CodefApiException extends BusinessException {

    public CodefApiException(String message) {
        super(ErrorCode.CODEF_API_ERROR, message);
    }
}
