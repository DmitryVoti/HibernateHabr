package ru.habr.hibernate.example.app;

import lombok.extern.slf4j.Slf4j;
import org.h2.tools.Server;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.jsoup.nodes.Document;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.fetcher.HabrPageFetcher;
import ru.habr.hibernate.example.fetcher.JsoupHabrPageFetcher;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.parser.MockHabrParser;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.service.AuthorUpsertService;
import ru.habr.hibernate.example.service.CategoryUpsertService;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class AppRunner {

    private static final long PAGE_DELAY_MS = 800L;
    private static final int BATCH_SIZE = 30;

    private final HabrPageFetcher pageFetcher;
    private final HabrParser parser;
    private final long periodSeconds;
    private final boolean enableH2Console;
    private final int maxPages;

    public AppRunner(HabrPageFetcher pageFetcher, HabrParser parser, long periodSeconds, boolean enableH2Console) {
        this(pageFetcher, parser, periodSeconds, enableH2Console, 1);
    }

    public AppRunner(
            HabrPageFetcher pageFetcher,
            HabrParser parser,
            long periodSeconds,
            boolean enableH2Console,
            int maxPages
    ) {
        if (maxPages < 1) {
            throw new IllegalArgumentException("maxPages должен быть >= 1");
        }
        this.pageFetcher = pageFetcher;
        this.parser = parser;
        this.periodSeconds = periodSeconds;
        this.enableH2Console = enableH2Console;
        this.maxPages = maxPages;
    }

    public void run() {
        Server webServer = startH2ConsoleIfEnabled();

        SessionFactory sessionFactory = new Configuration().configure().buildSessionFactory();

        AuthorRepository authorRepository = new AuthorRepository(sessionFactory);
        CategoryRepository categoryRepository = new CategoryRepository(sessionFactory);
        PublicationRepository publicationRepository = new PublicationRepository(sessionFactory);
        PublicationMapper publicationMapper = new PublicationMapper();

        AuthorUpsertService authorUpsertService = new AuthorUpsertService(authorRepository, publicationMapper);
        CategoryUpsertService categoryUpsertService = new CategoryUpsertService(categoryRepository, publicationMapper);
        HabrSyncService syncService = new HabrSyncService(
                sessionFactory,
                authorUpsertService,
                categoryUpsertService,
                publicationRepository,
                publicationMapper
        );

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        Runnable syncTask = () -> {
            try {
                List<ParsedPublicationDto> all = new ArrayList<>();
                if (parser instanceof MockHabrParser) {
                    all = parser.parseArticles(null);
                } else if (pageFetcher instanceof JsoupHabrPageFetcher jsoupFetcher && maxPages > 1) {
                    for (int page = 1; page <= maxPages; page++) {
                        if (page > 1) {
                            Thread.sleep(PAGE_DELAY_MS);
                        }
                        Document doc = jsoupFetcher.fetch(page);
                        List<ParsedPublicationDto> pageArticles = parser.parseArticles(doc);
                        if (pageArticles.isEmpty()) {
                            break;
                        }
                        all.addAll(pageArticles);
                        if (allAlreadyExist(sessionFactory, publicationRepository, pageArticles)) {
                            break;
                        }
                    }
                } else {
                    all = parser.parseArticles(pageFetcher.fetch(null));
                }

                if (!all.isEmpty()) {
                    for (int i = 0; i < all.size(); i += BATCH_SIZE) {
                        syncService.saveOrUpdateArticles(all.subList(i, Math.min(i + BATCH_SIZE, all.size())));
                    }
                    log.info("[{}] Синхронизировано статей: {}", LocalDateTime.now(), all.size());
                } else {
                    log.info("[{}] Новых данных не получено.", LocalDateTime.now());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.error("Ошибка во время выполнения задачи по расписанию: {}", e.getMessage(), e);
            }
        };

        registerShutdownHook(scheduler, sessionFactory, webServer);

        new ResilientTaskScheduler(scheduler)
                .scheduleWithFixedDelay(syncTask, 0, periodSeconds, TimeUnit.SECONDS);
    }

    private boolean allAlreadyExist(
            SessionFactory sessionFactory,
            PublicationRepository publicationRepository,
            List<ParsedPublicationDto> pageArticles
    ) {
        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        try {
            boolean allExist = pageArticles.stream()
                    .allMatch(dto -> publicationRepository.findByFullTextUrl(dto.fullTextUrl()).isPresent());
            tx.commit();
            return allExist;
        } catch (Exception e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            return false;
        }
    }

    private Server startH2ConsoleIfEnabled() {
        if (!enableH2Console) {
            return null;
        }
        try {
            Server webServer = Server.createWebServer("-web", "-webAllowOthers", "-webPort", "8082").start();
            log.info("H2 консоль доступна по адресу: {}", webServer.getURL());
            return webServer;
        } catch (SQLException e) {
            log.error("Не удалось запустить H2 консоль: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void registerShutdownHook(
            ScheduledExecutorService scheduler,
            SessionFactory sessionFactory,
            Server webServer
    ) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Остановка приложения, закрытие соединений...");
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }

            if (webServer != null) {
                webServer.stop();
            }

            if (sessionFactory != null && !sessionFactory.isClosed()) {
                sessionFactory.close();
            }
            log.info("Ресурсы успешно освобождены.");
        }));
    }
}