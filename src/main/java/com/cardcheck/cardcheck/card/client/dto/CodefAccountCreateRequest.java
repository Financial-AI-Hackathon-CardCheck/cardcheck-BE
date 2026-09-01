package com.cardcheck.cardcheck.card.client.dto;

import java.util.List;

/**
 * 계정 등록(커넥티드아이디 발급) 요청 (POST {host}/v1/account/create).
 * CODEF 스펙상 organization/loginType/id/password 등은 최상위가 아니라
 * accountList 배열 안의 각 계정 항목(CodefAccountItem)에 담아야 한다.
 */
public record CodefAccountCreateRequest(
        List<CodefAccountItem> accountList
) {
    public static CodefAccountCreateRequest of(CodefAccountItem accountItem) {
        return new CodefAccountCreateRequest(List.of(accountItem));
    }
}
