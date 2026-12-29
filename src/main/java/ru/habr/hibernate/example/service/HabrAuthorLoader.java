package ru.habr.hibernate.example.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.fetcher.HabrAuthorPageFetcher;
import ru.habr.hibernate.example.parser.HabrAuthorParser;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@RequiredArgsConstructor
public class HabrAuthorLoader {

    private final HabrAuthorPageFetcher fetcher;
    private final HabrAuthorParser parser;
    private final Map<String, ParsedAuthorDto> cache = new ConcurrentHashMap<>();

    public ParsedAuthorDto load(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return null;
        }
        return cache.computeIfAbsent(nickname, this::fetchOrFallback);
    }

    private ParsedAuthorDto fetchOrFallback(String nickname) {
        try {
            return parser.parse(fetcher.fetchByNickname(nickname));
        } catch (Exception e) {
            log.warn("Не удалось загрузить профиль автора '{}', используем только nickname: {}", nickname, e.getMessage());
            return null;
        }
    }
}