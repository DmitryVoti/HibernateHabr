package ru.habr.hibernate.example;

import ru.habr.hibernate.example.app.AppRunner;
import ru.habr.hibernate.example.fetcher.JsoupHabrPageFetcher;
import ru.habr.hibernate.example.parser.JsoupHabrParser;

public class Main {
    public static void main(String[] args) {
        new AppRunner(new JsoupHabrPageFetcher(), new JsoupHabrParser(), 99999L, true, 50).run();
    }
}