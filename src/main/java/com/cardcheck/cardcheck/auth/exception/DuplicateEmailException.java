package com.cardcheck.cardcheck.auth.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * 이미 가입된 이메일로 회원가입을 시도할 때 발생하는 예외.
 */
public class DuplicateEmailException extends BusinessException {

    public DuplicateEmailException(String email) {
        super(ErrorCode.DUPLICATE_EMAIL, "이미 가입된 이메일입니다: " + email);
    }
}
