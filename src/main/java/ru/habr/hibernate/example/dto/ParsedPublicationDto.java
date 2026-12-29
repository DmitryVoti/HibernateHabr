package ru.habr.hibernate.example.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ParsedPublicationDto(
        String title,
        LocalDateTime publishedAt,
        Integer readingTime,
        Integer viewsCount,
        String previewText,
        String imageUrl,
        String fullTextUrl,
        ParsedAuthorDto author,
        List<ParsedCategoryDto> categories
) {
    public record ParsedCategoryDto(
            String slug,
            String title
    ) {
    }
}