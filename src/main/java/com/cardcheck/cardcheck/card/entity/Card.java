package com.cardcheck.cardcheck.card.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * CODEF 연동으로 등록된 사용자의 보유 카드.
 */
@Entity
@Table(name = "cards")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    /** CODEF 계정 등록으로 발급받은 커넥티드아이디 (해당 기관 로그인 세션의 키). */
    @Column(nullable = false, length = 100)
    private String connectedId;

    /** CODEF 기관코드 (카드사 코드). */
    @Column(nullable = false, length = 20)
    private String organization;

    @Column(nullable = false, length = 100)
    private String cardName;

    /** 마스킹된 카드번호 (CODEF가 마스킹해서 내려줌). */
    @Column(nullable = false, length = 50)
    private String cardNo;

    @Column(length = 50)
    private String cardMemberName;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /**
     * 카드 숨김 여부. false면 GET /cards 기본 응답과 추천(RecommendationService) 계산에서 제외된다.
     * 하드 삭제가 아니므로 거래내역(Transaction)과 sync는 숨긴 뒤에도 그대로 유지/동작한다.
     * columnDefinition으로 DEFAULT 1(true)을 명시해, ddl-auto=update로 컬럼이 추가될 때
     * 기존에 저장돼 있던 카드들도 전부 true(보임)로 채워지도록 한다. (지정하지 않으면 MySQL이
     * NOT NULL 컬럼 추가 시 숫자 타입 암묵적 기본값인 0=false로 채워, 기존 카드가 전부 숨겨지는
     * 의도치 않은 결과가 된다.)
     */
    @Column(nullable = false, columnDefinition = "TINYINT(1) DEFAULT 1")
    private boolean isActive = true;

    @Builder
    public Card(Long userId, String connectedId, String organization, String cardName,
                String cardNo, String cardMemberName) {
        this.userId = userId;
        this.connectedId = connectedId;
        this.organization = organization;
        this.cardName = cardName;
        this.cardNo = cardNo;
        this.cardMemberName = cardMemberName;
        this.isActive = true;
    }

    public void hide() {
        this.isActive = false;
    }

    public void show() {
        this.isActive = true;
    }
}
