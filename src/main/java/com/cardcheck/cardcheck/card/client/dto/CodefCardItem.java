package com.cardcheck.cardcheck.card.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 보유카드 조회 응답의 카드 한 건. */
public record CodefCardItem(
        @JsonProperty("resCardName") String cardName,
        @JsonProperty("resCardNo") String cardNo,
        @JsonProperty("resCardMemberName") String cardMemberName
) {
}
