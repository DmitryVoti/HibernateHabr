package ru.habr.hibernate.example.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
import ru.habr.hibernate.example.fetcher.JsoupHabrAuthorPageFetcher;
import ru.habr.hibernate.example.service.HabrAuthorLoader;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class JsoupHabrParser implements HabrParser {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+)");

    private final HabrAuthorLoader habrAuthorLoader;

    public JsoupHabrParser() {
        this(new HabrAuthorLoader(new JsoupHabrAuthorPageFetcher(), new JsoupHabrAuthorParser()));
    }

    public JsoupHabrParser(HabrAuthorLoader habrAuthorLoader) {
        this.habrAuthorLoader = Objects.requireNonNull(habrAuthorLoader, "habrAuthorLoader");
    }

    @Override
    public List<ParsedPublicationDto> parseArticles(Document document) {
        if (document == null) {
            log.warn("Передан null Document в JsoupHabrParser");
            return List.of();
        }

        String source = document.location().isBlank() ? "document" : document.location();
        Elements articles = document.select("article.tm-articles-list__item");
        log.info("Найдено карточек статей на {}: {}", source, articles.size());

        List<ParsedPublicationDto> result = new ArrayList<>();
        for (Element article : articles) {
            try {
                ParsedPublicationDto dto = parseArticle(article, habrAuthorLoader);
                if (dto != null) {
                    result.add(dto);
                }
            } catch (Exception e) {
                log.error("Ошибка парсинга отдельной карточки статьи: {}", e.getMessage(), e);
            }
        }
        return result;
    }

    private ParsedPublicationDto parseArticle(Element article, HabrAuthorLoader habrAuthorLoader) {
        Element titleLink = article.selectFirst("a.tm-title__link");
        if (titleLink == null) {
            return null;
        }

        String title = titleLink.text().trim();
        String href = titleLink.attr("href");
        String fullTextUrl = href.startsWith("http") ? href : "https://habr.com" + href;

        LocalDateTime publishedAt = parseDateTime(article.selectFirst("time[datetime]"));
        Integer readingTime = extractFirstInt(article.selectFirst(".tm-article-reading-time__label"));
        Integer viewsCount = parseViews(article.selectFirst(".tm-icon-counter__value"));

        Element body = article.selectFirst(".article-formatted-body");
        String previewText = body != null ? body.text().trim() : "";
        if (previewText.length() > 1000) {
            previewText = previewText.substring(0, 1000);
        }

        Element img = article.selectFirst("img.lead-image, .lead .cover img, .tm-article-snippet__lead-image img");
        String imageUrl = img != null ? blankToNull(img.attr("src")) : null;

        List<ParsedCategoryDto> categories = parseCategories(article);

        return new ParsedPublicationDto(
                title,
                publishedAt,
                readingTime,
                viewsCount,
                previewText,
                imageUrl,
                fullTextUrl,
                habrAuthorLoader.load(parseAuthorNickname(article)),
                categories
        );
    }

    private String parseAuthorNickname(Element article) {
        Element userInfo = article.selectFirst("a.tm-user-info__username");
        if (userInfo == null) {
            return "unknown";
        }
        String href = userInfo.attr("href").replaceAll("/+$", "");
        int idx = href.lastIndexOf('/');
        if (idx < 0 || idx + 1 >= href.length()) {
            return "unknown";
        }
        String nickname = href.substring(idx + 1);
        return nickname.isBlank() ? null : nickname;
    }

    private List<ParsedCategoryDto> parseCategories(Element article) {
        Elements hubs = article.select("a.tm-publication-hub__link");
        List<ParsedCategoryDto> categories = new ArrayList<>();
        for (Element hub : hubs) {
            String href = hub.attr("href").replaceAll("/+$", "");
            int idx = href.lastIndexOf('/');
            String slug = idx >= 0 ? href.substring(idx + 1) : href;
            String title = hub.text().replace("*", "").trim();
            if (!slug.isBlank() && !title.isBlank()) {
                categories.add(new ParsedCategoryDto(slug.toLowerCase(), title));
            }
        }
        if (categories.isEmpty()) {
            categories.add(new ParsedCategoryDto("habr-feed", "Лента Habr"));
        }
        return categories;
    }

    private LocalDateTime parseDateTime(Element timeEl) {
        if (timeEl == null) {
            return LocalDateTime.now();
        }
        String raw = timeEl.attr("datetime");
        if (raw.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return OffsetDateTime.parse(raw).toLocalDateTime();
        } catch (Exception ignored) {
            return LocalDateTime.now();
        }
    }

    private Integer parseViews(Element viewsEl) {
        if (viewsEl == null) {
            return 0;
        }
        String raw = viewsEl.text().trim().toLowerCase().replace(",", ".");
        try {
            if (raw.endsWith("k")) {
                return (int) (Double.parseDouble(raw.substring(0, raw.length() - 1)) * 1000);
            }
            Matcher matcher = NUMBER_PATTERN.matcher(raw.replaceAll("\\s+", ""));
            return matcher.find() ? Integer.parseInt(matcher.group(1)) : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    private Integer extractFirstInt(Element el) {
        if (el == null) {
            return null;
        }
        Matcher matcher = NUMBER_PATTERN.matcher(el.text());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : null;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}