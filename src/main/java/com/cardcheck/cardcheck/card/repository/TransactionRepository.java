package com.cardcheck.cardcheck.card.repository;

import com.cardcheck.cardcheck.card.entity.Card;
import com.cardcheck.cardcheck.card.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    boolean existsByCardAndApprovalNo(Card card, String approvalNo);

    List<Transaction> findAllByCardOrderByApprovedAtDesc(Card card);

    /** 소비 분석(추천)용: 사용자의 최근 거래내역만 조회. */
    List<Transaction> findAllByCard_UserIdAndApprovedAtAfter(Long userId, LocalDateTime after);

    /** 최근 거래내역이 없을 때(테스트 데이터 등) 전체 기간으로 폴백 조회. */
    List<Transaction> findAllByCard_UserId(Long userId);
}
