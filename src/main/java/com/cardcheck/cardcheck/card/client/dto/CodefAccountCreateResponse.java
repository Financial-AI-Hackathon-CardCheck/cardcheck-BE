package com.cardcheck.cardcheck.card.client.dto;

import java.util.List;

/**
 * data는 배열이 아니라 단일 객체이며, 그 안에 accountList 각 항목의 처리 결과(successList/errorList)와
 * 최종 발급된 connectedId가 함께 담겨 내려온다.
 */
public record CodefAccountCreateResponse(
        CodefResult result,
        CodefAccountCreateData data
) {

    public record CodefAccountCreateData(
            List<CodefAccountResult> successList,
            List<CodefAccountResult> errorList,
            String connectedId
    ) {
    }

    /** successList/errorList에 담기는 계정 항목별 처리 결과. */
    public record CodefAccountResult(
            String clientType,
            String code,
            String loginType,
            String countryCode,
            String organization,
            String extraMessage,
            String businessType,
            String message,
            String transactionId
    ) {
    }
}
