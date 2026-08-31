package com.cardcheck.cardcheck.card.exception;

import com.cardcheck.cardcheck.common.exception.BusinessException;
import com.cardcheck.cardcheck.common.exception.ErrorCode;

/**
 * 요청한 카드가 존재하지 않거나, 존재하더라도 요청한 사용자의 소유가 아닐 때 발생.
 * 소유 여부를 굳이 구분해 노출하지 않기 위해 404로 통일한다.
 */
public class CardNotFoundException extends BusinessException {

    public CardNotFoundException() {
        super(ErrorCode.CARD_NOT_FOUND);
    }
}
