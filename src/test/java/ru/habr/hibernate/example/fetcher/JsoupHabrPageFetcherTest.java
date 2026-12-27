package ru.habr.hibernate.example.fetcher;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrPageFetcherTest {

    @Test
    void shouldThrowIllegalStateOnUnreachableEndpoint() {
        JsoupHabrPageFetcher fetcher = new JsoupHabrPageFetcher("http://127.0.0.1:1/invalid", 500);

        assertThrows(IllegalStateException.class, fetcher::fetch);
    }
}