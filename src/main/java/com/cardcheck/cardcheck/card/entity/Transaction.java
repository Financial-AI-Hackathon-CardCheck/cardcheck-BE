package com.cardcheck.cardcheck.card.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CODEF 승인내역(거래내역) 조회로 동기화된 카드 사용 내역 한 건.
 * (card_id, approval_no) 조합으로 중복 저장을 방지한다.
 */
@Entity
@Table(name = "transactions", uniqueConstraints = @UniqueConstraint(columnNames = {"card_id", "approval_no"}))
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id", nullable = false)
    private Card card;

    /** CODEF가 내려주는 승인번호. 카드 내에서 유일. */
    @Column(name = "approval_no", nullable = false, length = 50)
    private String approvalNo;

    @Column(nullable = false, length = 100)
    private String merchantName;

    /** CODEF의 resMemberStoreType 원본 값. CategoryClassificationService(AI) 분류에 쓰이는 원시값이라 그대로 보존한다. */
    @Column(length = 100)
    private String merchantType;

    /** CategoryClassificationService(AI)로 분류한 우리 서비스 카테고리 (예: "카페", "대중교통"). 기존 데이터는 재분류 전까지 null. */
    @Column(length = 30)
    private String category;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDateTime approvedAt;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public Transaction(Card card, String approvalNo, String merchantName, String merchantType, String category,
                        BigDecimal amount, LocalDateTime approvedAt) {
        this.card = card;
        this.approvalNo = approvalNo;
        this.merchantName = merchantName;
        this.merchantType = merchantType;
        this.category = category;
        this.amount = amount;
        this.approvedAt = approvedAt;
    }

    /** 관리자 재분류 API에서 기존 데이터의 category를 갱신할 때 사용한다. */
    public void updateCategory(String category) {
        this.category = category;
    }
}
