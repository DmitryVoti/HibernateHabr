package ru.habr.hibernate.example.parser;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.math.BigDecimal;

public class JsoupHabrAuthorParser implements HabrAuthorParser {

    private static final String DEFAULT_NICKNAME  = "unknown";
    private static final String DEFAULT_NAME      = "Unknown";
    private static final BigDecimal DEFAULT_RATING = BigDecimal.ZERO;
    private static final int DEFAULT_FOLLOWERS      = 0;

    private static final String SEL_NICKNAME = "a.nickname";
    private static final String SEL_NAME     = "span.name";
    private static final String SEL_STAT     = "div.stats-container .stat";
    private static final String LABEL_RATING    = "Рейтинг";
    private static final String LABEL_FOLLOWERS = "Подписчики";

    @Override
    public ParsedAuthorDto parse(Document document) {
        if (document == null) {
            return defaults();
        }

        String nickname = DEFAULT_NICKNAME;
        String name     = DEFAULT_NAME;
        BigDecimal rating = DEFAULT_RATING;
        int followers     = DEFAULT_FOLLOWERS;

        Element nickEl = document.selectFirst(SEL_NICKNAME);
        if (nickEl != null) {
            String nick = nickEl.text().trim();
            if (nick.startsWith("@")) nick = nick.substring(1);
            if (!nick.isEmpty()) nickname = nick;
        }

        Element nameEl = document.selectFirst(SEL_NAME);
        if (nameEl != null && !nameEl.text().isBlank()) {
            name = nameEl.text().trim();
        }

        for (Element stat : document.select(SEL_STAT)) {
            Element label   = stat.selectFirst(".label");
            Element counter = stat.selectFirst(".counter");
            if (label == null || counter == null) continue;

            String labelText = label.text().trim();
            String valueText = counter.text().trim();

            if (LABEL_RATING.equalsIgnoreCase(labelText)) {
                BigDecimal r = parseDecimal(valueText);
                if (r != null) rating = r;
            } else if (LABEL_FOLLOWERS.equalsIgnoreCase(labelText)) {
                Integer f = parseInt(valueText);
                if (f != null) followers = f;
            }
        }

        return new ParsedAuthorDto(nickname, name, rating, followers);
    }

    private ParsedAuthorDto defaults() {
        return new ParsedAuthorDto(
                DEFAULT_NICKNAME, DEFAULT_NAME, DEFAULT_RATING, DEFAULT_FOLLOWERS);
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null) return null;
        String normalized = raw
                .replace("\u00A0", "")
                .replace(" ", "")
                .replace(",", ".")
                .trim();
        if (normalized.isEmpty()) return null;
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInt(String raw) {
        if (raw == null) return null;
        String normalized = raw
                .replace("\u00A0", "")
                .replace(" ", "")
                .trim();
        if (normalized.isEmpty()) return null;
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}