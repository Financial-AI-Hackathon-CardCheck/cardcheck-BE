package com.cardcheck.cardcheck.card.client.dto;

import java.util.List;

/**
 * 계정 등록(커넥티드아이디 발급) 요청 (POST {host}/v1/account/create).
 * password는 반드시 CODEF public_key로 RSA 암호화된 값이어야 한다.
 */
public record CodefAccountCreateRequest(
        String organization,
        String loginType,
        String id,
        String password,
        List<String> accountList
) {
}
