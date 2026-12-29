package ru.habr.hibernate.example.mapper;

import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ArticleMapperTest {

    private final PublicationMapper mapper = new PublicationMapper();

    @Test
    void shouldCreatePublicationAndKeepAllBidirectionalRelations() {
        Author author = new Author();
        author.setNickname("ivan_dev");
        author.setName("Иван");

        Category javaCategory = new Category();
        javaCategory.setSlug("java");
        javaCategory.setTitle("Java");

        Category databaseCategory = new Category();
        databaseCategory.setSlug("database");
        databaseCategory.setTitle("Базы данных");

        ParsedPublicationDto dto = dto(
                "Заголовок",
                "https://habr.com/ru/articles/1/",
                List.of(
                        new ParsedCategoryDto("java", "Java"),
                        new ParsedCategoryDto("database", "Базы данных")
                )
        );

        Publication publication = mapper.toPublicationEntity(
                dto,
                author,
                Set.of(javaCategory, databaseCategory)
        );

        assertNotNull(publication.getInfo());
        assertSame(publication, publication.getInfo().getPublication());
        assertEquals(dto.fullTextUrl(), publication.getInfo().getFullTextUrl());

        assertSame(author, publication.getAuthor());
        assertTrue(author.getPublications().contains(publication));

        assertEquals(2, publication.getCategories().size());
        assertTrue(publication.getCategories().containsAll(Set.of(javaCategory, databaseCategory)));
        assertTrue(javaCategory.getPublications().contains(publication));
        assertTrue(databaseCategory.getPublications().contains(publication));
    }

    @Test
    void shouldUpdateExistingPublicationWithoutLosingIdOrStaleRelations() {
        Author oldAuthor = new Author();
        oldAuthor.setNickname("old_author");
        Author newAuthor = new Author();
        newAuthor.setNickname("new_author");

        Category oldCategory = new Category();
        oldCategory.setSlug("old");
        oldCategory.setTitle("Старая категория");
        Category newCategory = new Category();
        newCategory.setSlug("new");
        newCategory.setTitle("Новая категория");

        Publication existing = new Publication();
        existing.setId(42L);
        existing.setTitle("Старый заголовок");
        existing.setAuthor(oldAuthor);
        oldAuthor.addPublication(existing);
        existing.addCategory(oldCategory);

        ParsedPublicationDto updatedDto = dto(
                "Новый заголовок",
                "https://habr.com/ru/articles/1/",
                List.of(new ParsedCategoryDto("new", "Новая категория"))
        );

        mapper.updatePublicationEntity(existing, updatedDto, newAuthor, Set.of(newCategory));

        assertEquals(42L, existing.getId());
        assertEquals("Новый заголовок", existing.getTitle());
        assertEquals(500, existing.getViewsCount());
        assertNotNull(existing.getInfo());
        assertSame(existing, existing.getInfo().getPublication());

        assertSame(newAuthor, existing.getAuthor());
        assertFalse(oldAuthor.getPublications().contains(existing));
        assertTrue(newAuthor.getPublications().contains(existing));

        assertEquals(Set.of(newCategory), existing.getCategories());
        assertFalse(oldCategory.getPublications().contains(existing));
        assertTrue(newCategory.getPublications().contains(existing));
    }

    private ParsedPublicationDto dto(
            String title,
            String url,
            List<ParsedCategoryDto> categories
    ) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.of(2026, 12, 24, 12, 0),
                5,
                500,
                "Превью",
                "https://habr.com/img.png",
                url,
                new ParsedAuthorDto("ivan_dev", "Иван", BigDecimal.ONE, 10),
                categories
        );
    }
}
