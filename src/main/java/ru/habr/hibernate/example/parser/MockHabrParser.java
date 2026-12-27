package ru.habr.hibernate.example.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class MockHabrParser implements HabrParser {

    private final AtomicInteger runCounter = new AtomicInteger(0);

    @Override
    public List<ParsedPublicationDto> parseArticles(Document document) {
        int run = runCounter.incrementAndGet();
        log.info("Используется MockHabrParser (запуск #{})", run);

        int viewsBoost = run * 150;

        ParsedAuthorDto author1 = new ParsedAuthorDto(
                "ivan_dev",
                "Иван Петров",
                new BigDecimal("4.25"),
                1200
        );
        List<ParsedCategoryDto> categories1 = List.of(
                new ParsedCategoryDto("java", "Java"),
                new ParsedCategoryDto("hibernate", "Hibernate")
        );

        ParsedPublicationDto pub1 = new ParsedPublicationDto(
                "ORM Hibernate на практике с H2",
                LocalDateTime.of(2026, 12, 20, 12, 0),
                7,
                1000 + viewsBoost,
                "Разбираем связи OneToOne, ManyToOne и ManyToMany.",
                "https://habr.com/images/hibernate-preview.png",
                "https://habr.com/ru/articles/900001/",
                author1,
                categories1
        );

        ParsedAuthorDto author2 = new ParsedAuthorDto(
                "elena_qa",
                "Елена Смирнова",
                new BigDecimal("3.80"),
                540
        );
        List<ParsedCategoryDto> categories2 = List.of(
                new ParsedCategoryDto("databases", "Базы данных")
        );

        ParsedPublicationDto pub2 = new ParsedPublicationDto(
                "Логирование в Logback: разделяем INFO и ERROR",
                LocalDateTime.of(2026, 12, 22, 18, 30),
                5,
                600 + viewsBoost,
                "Как развести штатные события и ошибки по разным файлам.",
                null,
                "https://habr.com/ru/articles/900002/",
                author2,
                categories2
        );

        return List.of(pub1, pub2);
    }
}