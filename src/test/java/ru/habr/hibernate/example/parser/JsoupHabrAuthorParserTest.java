package ru.habr.hibernate.example.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrAuthorParserTest {

    private final JsoupHabrAuthorParser parser = new JsoupHabrAuthorParser();

    @Test
    void shouldParseCommaDecimalAndGroupedFollowers() throws Exception {
        ParsedAuthorDto author = parser.parse(readFixture("/fixtures/authors/profile-1.html"));

        assertEquals("fixture_author_one", author.nickname());
        assertEquals("Тестовый автор 1", author.name());
        assertEquals(0, new BigDecimal("4.25").compareTo(author.rating()));
        assertEquals(1234, author.followersCount());
    }

    @Test
    void shouldParseDotDecimal() throws Exception {
        ParsedAuthorDto author = parser.parse(readFixture("/fixtures/authors/profile-2.html"));

        assertEquals("fixture_author_two", author.nickname());
        assertEquals("Тестовый автор 2", author.name());
        assertEquals(0, new BigDecimal("8.40").compareTo(author.rating()));
        assertEquals(567, author.followersCount());
    }

    private Document readFixture(String resource) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Не найден тестовый HTML-файл: " + resource);
            return Jsoup.parse(input, StandardCharsets.UTF_8.name(), "https://habr.com/ru/users/");
        }
    }
}
