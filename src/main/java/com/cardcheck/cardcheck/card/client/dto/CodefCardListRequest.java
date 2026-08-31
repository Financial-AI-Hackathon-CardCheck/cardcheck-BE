package com.cardcheck.cardcheck.card.client.dto;

/** 보유카드 조회 요청 (POST {host}/v1/kr/card/p/account/card-list). */
public record CodefCardListRequest(
        String organization,
        String connectedId
) {
}
