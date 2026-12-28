package ru.habr.hibernate.example.dto;

import java.math.BigDecimal;

public record ParsedAuthorDto(
        String nickname,
        String name,
        BigDecimal rating,
        Integer followersCount
) {
}