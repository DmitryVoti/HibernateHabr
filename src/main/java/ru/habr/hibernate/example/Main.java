package ru.habr.hibernate.example;

import ru.habr.hibernate.example.app.AppRunner;
import ru.habr.hibernate.example.parser.JsoupHabrParser;

public class Main {
    public static void main(String[] args) {
        new AppRunner(new JsoupHabrParser(), 300L, true).run();
    }
}