package ru.habr.hibernate.example.mapper;

import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ArticleMapperTest {

    private final PublicationMapper mapper = new PublicationMapper();

    @Test
    void shouldCreatePublicationWithBidirectionalInfoAndLinks() {
        Author author = new Author();
        author.setId(1L);
        author.setNickname("ivan_dev");

        Category javaCat = new Category();
        javaCat.setSlug("java");
        javaCat.setTitle("Java");

        ParsedPublicationDto dto = new ParsedPublicationDto(
                "Заголовок",
                LocalDateTime.of(2026, 12, 24, 12, 0),
                5,
                100,
                "Превью",
                "https://habr.com/img.png",
                "https://habr.com/ru/articles/1/",
                new ParsedAuthorDto("ivan_dev", "Иван", BigDecimal.ONE, 10),
                List.of(new ParsedCategoryDto("java", "Java"))
        );

        Publication pub = mapper.toPublicationEntity(dto, author, new HashSet<>(Set.of(javaCat)));

        assertNotNull(pub.getInfo());
        assertSame(pub, pub.getInfo().getPublication());
        assertEquals("https://habr.com/ru/articles/1/", pub.getInfo().getFullTextUrl());
        assertSame(author, pub.getAuthor());
        assertTrue(pub.getCategories().contains(javaCat));
        assertTrue(javaCat.getPublications().contains(pub));
    }

    @Test
    void shouldUpdateExistingPublicationWithoutLosingId() {
        Author author = new Author();
        author.setNickname("ivan_dev");

        Publication existing = new Publication();
        existing.setId(42L);
        existing.setTitle("Старый");
        existing.setViewsCount(10);

        ParsedPublicationDto updatedDto = new ParsedPublicationDto(
                "Новый заголовок",
                LocalDateTime.of(2026, 12, 25, 10, 0),
                8,
                500,
                "Новое превью",
                null,
                "https://habr.com/ru/articles/1/",
                new ParsedAuthorDto("ivan_dev", "Иван", BigDecimal.ONE, 10),
                List.of()
        );

        mapper.updatePublicationEntity(existing, updatedDto, author, Set.of());

        assertEquals(42L, existing.getId());
        assertEquals("Новый заголовок", existing.getTitle());
        assertEquals(500, existing.getViewsCount());
        assertNotNull(existing.getInfo());
        assertSame(existing, existing.getInfo().getPublication());
    }
}