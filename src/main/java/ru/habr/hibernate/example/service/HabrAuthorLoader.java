package ru.habr.hibernate.example.service;

import lombok.AllArgsConstructor;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.fetcher.HabrAuthorPageFetcher;
import ru.habr.hibernate.example.parser.HabrAuthorParser;

@AllArgsConstructor
public class HabrAuthorLoader {

    private final HabrAuthorPageFetcher fetcher;
    private final HabrAuthorParser parser;

    public ParsedAuthorDto load(String nickname) {
        return parser.parse(fetcher.fetchByNickname(nickname));
    }
}