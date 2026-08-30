package com.cardcheck.cardcheck.auth.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * 로그인 시 이메일이 존재하지 않거나 비밀번호가 일치하지 않을 때 발생하는 예외.
 * 둘 중 어느 쪽이 틀렸는지 노출하지 않기 위해 동일한 메시지를 사용한다.
 */
public class InvalidCredentialsException extends BusinessException {

    public InvalidCredentialsException() {
        super(ErrorCode.INVALID_CREDENTIALS);
    }
}
