package ru.habr.hibernate.example.fetcher;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;

@Slf4j
public class JsoupHabrPageFetcher implements HabrPageFetcher {

    private static final String DEFAULT_URL = "https://habr.com/ru/articles/";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private final String feedUrl;
    private final int timeoutMs;

    public JsoupHabrPageFetcher() {
        this(DEFAULT_URL, 15_000);
    }

    public JsoupHabrPageFetcher(String feedUrl) {
        this.feedUrl = (feedUrl == null || feedUrl.isBlank()) ? DEFAULT_URL : feedUrl;
        this.timeoutMs = 15_000;
    }

    public JsoupHabrPageFetcher(String feedUrl, int timeoutMs) {
        this.feedUrl = (feedUrl == null || feedUrl.isBlank()) ? DEFAULT_URL : feedUrl;
        this.timeoutMs = timeoutMs;
    }

    public Document fetch() {
        return fetch(feedUrl);
    }

    @Override
    public Document fetch(String url) {
        String targetUrl = (url == null || url.isBlank()) ? feedUrl : url;
        try {
            log.info("Загрузка страницы Habr: {}", targetUrl);
            return Jsoup.connect(targetUrl)
                    .userAgent(USER_AGENT)
                    .timeout(timeoutMs)
                    .get();
        } catch (IOException e) {
            log.error("Не удалось загрузить страницу Habr [{}]: {}", targetUrl, e.getMessage(), e);
            throw new IllegalStateException("Не удалось загрузить страницу " + targetUrl, e);
        }
    }
}