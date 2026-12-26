package ru.habr.hibernate.example.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class JsoupHabrParser implements HabrParser {

    private static final String DEFAULT_URL = "https://habr.com/ru/articles/";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+)");

    private final String feedUrl;

    public JsoupHabrParser() {
        this(DEFAULT_URL);
    }

    public JsoupHabrParser(String feedUrl) {
        this.feedUrl = feedUrl;
    }

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        List<ParsedPublicationDto> result = new ArrayList<>();
        try {
            Document doc = Jsoup.connect(feedUrl)
                    .userAgent(USER_AGENT)
                    .timeout(15_000)
                    .get();

            Elements articles = doc.select("article.tm-articles-list__item");
            log.info("Найдено карточек статей на {}: {}", feedUrl, articles.size());

            for (Element article : articles) {
                try {
                    ParsedPublicationDto dto = parseArticle(article);
                    if (dto != null) {
                        result.add(dto);
                    }
                } catch (Exception e) {
                    log.error("Ошибка парсинга отдельной карточки статьи: {}", e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("Не удалось загрузить ленту Habr [{}]: {}", feedUrl, e.getMessage(), e);
        }
        return result;
    }

    private ParsedPublicationDto parseArticle(Element article) {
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

        ParsedAuthorDto author = parseAuthor(article);
        List<ParsedCategoryDto> categories = parseCategories(article);

        return new ParsedPublicationDto(
                title,
                publishedAt,
                readingTime,
                viewsCount,
                previewText,
                imageUrl,
                fullTextUrl,
                author,
                categories
        );
    }

    private ParsedAuthorDto parseAuthor(Element article) {
        Element userInfo = article.selectFirst("a.tm-user-info__username");
        String nickname = "unknown";
        String name = "Unknown";

        if (userInfo != null) {
            String text = userInfo.text().trim();
            if (!text.isEmpty()) {
                name = text;
            }
            String href = userInfo.attr("href");
            String cleaned = href.replaceAll("/+$", "");
            int idx = cleaned.lastIndexOf('/');
            if (idx >= 0 && idx + 1 < cleaned.length()) {
                nickname = cleaned.substring(idx + 1);
            } else if (!text.isEmpty()) {
                nickname = text;
            }
        }
        return new ParsedAuthorDto(nickname, name, BigDecimal.ZERO, 0);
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