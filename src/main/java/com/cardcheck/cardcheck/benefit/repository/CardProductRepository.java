package com.cardcheck.cardcheck.benefit.repository;

import com.cardcheck.cardcheck.benefit.entity.CardProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;

public interface CardProductRepository extends JpaRepository<CardProduct, Long> {

    @EntityGraph(attributePaths = "benefitRules")
    List<CardProduct> findAllByOrderByIdDesc();
}
