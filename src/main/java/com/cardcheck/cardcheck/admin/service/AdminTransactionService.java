package com.cardcheck.cardcheck.admin.service;

import com.cardcheck.cardcheck.admin.dto.ReclassifyResultResponse;
import com.cardcheck.cardcheck.card.entity.Transaction;
import com.cardcheck.cardcheck.card.service.CardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminTransactionService {

    private final CardService cardService;

    /** 이미 저장된 모든 거래를 다시 분류하고, 카테고리별 건수를 집계해서 돌려준다. */
    public ReclassifyResultResponse reclassifyAllTransactions() {
        List<Transaction> transactions = cardService.reclassifyAllTransactions();

        Map<String, Long> categoryCounts = transactions.stream()
                .collect(Collectors.groupingBy(
                        Transaction::getCategory,
                        TreeMap::new,
                        Collectors.counting()));

        return new ReclassifyResultResponse(transactions.size(), categoryCounts);
    }
}
