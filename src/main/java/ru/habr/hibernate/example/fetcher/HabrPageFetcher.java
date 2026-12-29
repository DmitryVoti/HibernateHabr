package ru.habr.hibernate.example.fetcher;

import org.jsoup.nodes.Document;

public interface HabrPageFetcher {
    Document fetch(String url);
}