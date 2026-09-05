package com.cardcheck.cardcheck.benefit.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * LLM 호출 실패, 응답이 JSON이 아니거나 파싱 불가한 경우 발생.
 * 관리자에게 "다시 시도하거나 수동 입력이 필요하다"는 안내를 전달하기 위한 예외.
 */
public class BenefitParsingException extends BusinessException {

    public BenefitParsingException(String message) {
        super(ErrorCode.BENEFIT_PARSING_FAILED, message);
    }
}
