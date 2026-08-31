package com.cardcheck.cardcheck.card.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 카드 연동(계정 등록) 요청. organization은 CODEF 기관코드(카드사 코드).
 * password는 평문으로 받아 서버에서 즉시 RSA 암호화 후 CODEF로 전송하며, 절대 DB에 저장하지 않는다.
 */
public record ConnectCardRequest(

        @NotBlank(message = "기관코드는 필수입니다.")
        String organization,

        @NotBlank(message = "로그인 아이디는 필수입니다.")
        String loginId,

        @NotBlank(message = "비밀번호는 필수입니다.")
        String password
) {
}
