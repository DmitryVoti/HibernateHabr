package ru.habr.hibernate.example.fetcher;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.IOException;

@Slf4j
public class JsoupHabrAuthorPageFetcher implements HabrAuthorPageFetcher {

    private static final String DEFAULT_BASE_URL = "https://habr.com/ru/users/";
    private static final int DEFAULT_TIMEOUT_MS = 15_000;
    private static final long RETRY_DELAY_MS = 600L;

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private final String baseUrl;
    private final int timeoutMs;

    public JsoupHabrAuthorPageFetcher() {
        this(DEFAULT_BASE_URL, DEFAULT_TIMEOUT_MS);
    }

    public JsoupHabrAuthorPageFetcher(String baseUrl) {
        this(baseUrl, DEFAULT_TIMEOUT_MS);
    }

    public JsoupHabrAuthorPageFetcher(String baseUrl, int timeoutMs) {
        this.baseUrl = normalizeBaseUrl(baseUrl);
        this.timeoutMs = timeoutMs > 0 ? timeoutMs : DEFAULT_TIMEOUT_MS;
    }

    @Override
    public Document fetchByNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            log.info("Никнейм автора пустой или null, загрузка страницы пропущена");
            return null;
        }
        String nick = nickname.trim();
        String targetUrl = baseUrl + nick + "/";

        IOException lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                log.info("Загрузка страницы автора Habr (попытка {}): {}", attempt, targetUrl);
                return Jsoup.connect(targetUrl)
                        .userAgent(USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                        .timeout(timeoutMs)
                        .get();
            } catch (IOException e) {
                lastError = e;
                log.warn("Не удалось загрузить страницу автора Habr [{}] (попытка {}): {}",
                        targetUrl, attempt, e.getMessage());
                if (attempt < 2) {
                    sleepQuietly(RETRY_DELAY_MS);
                }
            }
        }

        throw new IllegalStateException("Не удалось загрузить страницу " + targetUrl, lastError);
    }

    private static void sleepQuietly(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }
}