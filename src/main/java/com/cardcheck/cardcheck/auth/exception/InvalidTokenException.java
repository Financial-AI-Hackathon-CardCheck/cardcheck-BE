package com.cardcheck.cardcheck.auth.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * Refresh Token이 유효하지 않거나(서명 불일치, 만료) DB에 저장된 토큰과 다를 때 발생하는 예외.
 */
public class InvalidTokenException extends BusinessException {

    public InvalidTokenException() {
        super(ErrorCode.INVALID_TOKEN);
    }
}
