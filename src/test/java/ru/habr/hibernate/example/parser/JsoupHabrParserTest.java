package ru.habr.hibernate.example.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.fetcher.HabrAuthorPageFetcher;
import ru.habr.hibernate.example.service.HabrAuthorLoader;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrParserTest {

    @Test
    void shouldParseSavedFeedAndLoadAuthorsFromLocalHtmlFixture() throws Exception {
        String authorFixture = readFixtureText("/fixtures/authors/profile-1.html");

        HabrAuthorPageFetcher fixtureFetcher = nickname -> Jsoup.parse(
                authorFixture.replace("fixture_author_one", nickname),
                "https://habr.com/ru/users/" + nickname + "/"
        );
        HabrAuthorLoader authorLoader = new HabrAuthorLoader(fixtureFetcher, new JsoupHabrAuthorParser());
        JsoupHabrParser parser = new JsoupHabrParser(authorLoader);

        Document feed = readFixture("/fixtures/feed-1.html", "https://habr.com/ru/articles/");
        List<ParsedPublicationDto> articles = parser.parseArticles(feed);

        assertEquals(20, articles.size(), "Все карточки из локального снимка ленты должны быть распознаны");
        assertEquals("SashaDrap", articles.getFirst().author().nickname());
        assertEquals("Тестовый автор 1", articles.getFirst().author().name());
        assertEquals(0, articles.getFirst().author().rating().compareTo(new java.math.BigDecimal("4.25")));
        assertNotNull(articles.getFirst().title());
        assertTrue(articles.getFirst().fullTextUrl().startsWith("https://habr.com/ru/articles/"));
        assertFalse(articles.getFirst().categories().isEmpty());
    }

    private Document readFixture(String resource, String baseUri) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Не найден тестовый HTML-файл: " + resource);
            return Jsoup.parse(input, StandardCharsets.UTF_8.name(), baseUri);
        }
    }

    private String readFixtureText(String resource) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Не найден тестовый HTML-файл: " + resource);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
