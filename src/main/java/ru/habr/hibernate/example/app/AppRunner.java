package ru.habr.hibernate.example.app;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.fetcher.HabrPageFetcher;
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
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@AllArgsConstructor
public class AppRunner {

    private final HabrPageFetcher pageFetcher;
    private final HabrParser parser;
    private final long periodSeconds;
    private final boolean enableH2Console;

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
                Document document = (parser instanceof MockHabrParser)
                        ? null
                        : pageFetcher.fetch(null);
                List<ParsedPublicationDto> parsedArticles = parser.parseArticles(document);
                if (!parsedArticles.isEmpty()) {
                    syncService.saveOrUpdateArticles(parsedArticles);
                    log.info("[{}] Синхронизировано статей: {}", LocalDateTime.now(), parsedArticles.size());
                } else {
                    log.info("[{}] Новых данных не получено.", LocalDateTime.now());
                }
            } catch (Exception e) {
                log.error("Ошибка во время выполнения задачи по расписанию: {}", e.getMessage(), e);
            }
        };

        registerShutdownHook(scheduler, sessionFactory, webServer);

        scheduler.scheduleWithFixedDelay(syncTask, 0, periodSeconds, TimeUnit.SECONDS);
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