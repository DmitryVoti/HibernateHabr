package ru.habr.hibernate.example.parser;

import org.jsoup.nodes.Document;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;

public interface HabrAuthorParser {
    ParsedAuthorDto parse(Document document);
}