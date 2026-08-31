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

    @Builder
    public Card(Long userId, String connectedId, String organization, String cardName,
                String cardNo, String cardMemberName) {
        this.userId = userId;
        this.connectedId = connectedId;
        this.organization = organization;
        this.cardName = cardName;
        this.cardNo = cardNo;
        this.cardMemberName = cardMemberName;
    }
}
