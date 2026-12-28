package ru.habr.hibernate.example.fetcher;

import org.jsoup.nodes.Document;

public interface HabrAuthorPageFetcher {
    Document fetchByNickname(String nickname);
}