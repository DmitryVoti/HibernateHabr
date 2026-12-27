package ru.habr.hibernate.example.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrParserTest {

    @Test
    void shouldParseSavedHtmlFixtureOffline() throws Exception {
        Path fixture = Path.of("src/test/resources/fixtures/feed-1.html");
        Document doc = Jsoup.parse(fixture.toFile(), "UTF-8", "https://habr.com/ru/articles/");

        JsoupHabrParser parser = new JsoupHabrParser();
        List<ParsedPublicationDto> articles = parser.parseArticles(doc);

        assertNotNull(articles);
        assertFalse(articles.isEmpty());
        assertNotNull(articles.getFirst().title());
        assertNotNull(articles.getFirst().fullTextUrl());
    }
}