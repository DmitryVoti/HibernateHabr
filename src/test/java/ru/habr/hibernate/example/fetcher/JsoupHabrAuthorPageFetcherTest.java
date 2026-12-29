package ru.habr.hibernate.example.fetcher;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class JsoupHabrAuthorPageFetcherTest {

    @Test
    void shouldThrowIllegalStateOnUnreachableEndpointFor() {
        JsoupHabrAuthorPageFetcher fetcher = new JsoupHabrAuthorPageFetcher("http://127.0.0.1:1/invalid", 500);

        assertThrows(IllegalStateException.class, () -> fetcher.fetchByNickname("nickname"));
    }
}
