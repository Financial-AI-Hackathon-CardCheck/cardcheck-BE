package com.cardcheck.cardcheck.card.repository;

import com.cardcheck.cardcheck.card.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {

    List<Card> findAllByUserId(Long userId);

    List<Card> findAllByUserIdAndIsActiveTrue(Long userId);

    Optional<Card> findByIdAndUserId(Long id, Long userId);
}
