package com.cardcheck.cardcheck.card.repository;

import com.cardcheck.cardcheck.card.entity.Card;
import com.cardcheck.cardcheck.card.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    boolean existsByCardAndApprovalNo(Card card, String approvalNo);

    List<Transaction> findAllByCardOrderByApprovedAtDesc(Card card);
}
