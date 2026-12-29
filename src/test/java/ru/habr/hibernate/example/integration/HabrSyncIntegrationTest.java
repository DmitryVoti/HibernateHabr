package ru.habr.hibernate.example.integration;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.service.AuthorUpsertService;
import ru.habr.hibernate.example.service.CategoryUpsertService;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HabrSyncIntegrationTest {

    private static SessionFactory sessionFactory;
    private static AuthorRepository authorRepository;
    private static CategoryRepository categoryRepository;
    private static PublicationRepository publicationRepository;
    private static PublicationMapper mapper;
    private static HabrSyncService syncService;

    @BeforeAll
    static void init() {
        sessionFactory = new Configuration().configure().buildSessionFactory();
        authorRepository = new AuthorRepository(sessionFactory);
        categoryRepository = new CategoryRepository(sessionFactory);
        publicationRepository = new PublicationRepository(sessionFactory);
        mapper = new PublicationMapper();

        syncService = new HabrSyncService(
                sessionFactory,
                new AuthorUpsertService(authorRepository, mapper),
                new CategoryUpsertService(categoryRepository, mapper),
                publicationRepository,
                mapper
        );
    }

    @AfterAll
    static void tearDown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
        }
    }

    @BeforeEach
    void cleanDatabase() {
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();
        try {
            session.createNativeMutationQuery("DELETE FROM publication_categories").executeUpdate();
            session.createNativeMutationQuery("DELETE FROM infos").executeUpdate();
            session.createMutationQuery("DELETE FROM Publication").executeUpdate();
            session.createMutationQuery("DELETE FROM Author").executeUpdate();
            session.createMutationQuery("DELETE FROM Category").executeUpdate();
            session.clear();
            transaction.commit();
        } catch (Exception exception) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw exception;
        }
    }

    private ParsedPublicationDto dto(String url, String title, int views, BigDecimal rating) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.of(2026, 12, 24, 12, 0),
                5,
                views,
                "Превью",
                null,
                url,
                new ParsedAuthorDto("shared_dev", "Shared Dev", rating, 50),
                List.of(new ParsedCategoryDto("java", "Java"))
        );
    }

    private Session beginVerificationTransaction() {
        Session session = sessionFactory.getCurrentSession();
        session.beginTransaction();
        session.clear();
        return session;
    }

    @Test
    void shouldInsertArticlesWithoutDuplicatingSharedAuthorAndCategory() {
        syncService.saveOrUpdateArticles(List.of(
                dto("https://habr.com/ru/articles/1/", "Статья 1", 10, BigDecimal.valueOf(3.00)),
                dto("https://habr.com/ru/articles/2/", "Статья 2", 20, BigDecimal.valueOf(3.00))
        ));

        Session session = beginVerificationTransaction();
        try {
            assertEquals(2, publicationRepository.findAll().size(), "Должны сохраниться обе публикации");
            assertEquals(1, authorRepository.findAll().size(), "Общий автор должен храниться в одном экземпляре");
            assertEquals(1, categoryRepository.findAll().size(), "Общая категория должна храниться в одном экземпляре");
        } finally {
            session.getTransaction().commit();
        }
    }

    @Test
    void shouldUpdateViewsAndAuthorRatingOnRepeatedSynchronization() {
        String url = "https://habr.com/ru/articles/1/";
        syncService.saveOrUpdateArticles(List.of(dto(url, "Статья 1", 10, BigDecimal.valueOf(2.00))));
        syncService.saveOrUpdateArticles(List.of(dto(url, "Статья 1", 777, BigDecimal.valueOf(4.75))));

        Session session = beginVerificationTransaction();
        try {
            List<Publication> publications = publicationRepository.findAllWithDetails();
            assertEquals(1, publications.size(), "Повторная синхронизация не должна создавать дубликат");
            assertEquals(777, publications.getFirst().getViewsCount());
            assertEquals(0, BigDecimal.valueOf(4.75).compareTo(publications.getFirst().getAuthor().getRating()));
        } finally {
            session.getTransaction().commit();
        }
    }

    @Test
    void shouldRollbackAllChangesAndLeaveNoOrphanRecordsOnInvalidPublication() {
        ParsedPublicationDto invalidDto = dto(
                "https://habr.com/ru/articles/invalid/",
                null,
                10,
                BigDecimal.ONE
        );

        assertDoesNotThrow(() -> syncService.saveOrUpdateArticles(List.of(invalidDto)));

        Session session = beginVerificationTransaction();
        try {
            assertEquals(0, authorRepository.findAll().size(), "После rollback не должно остаться автора");
            assertEquals(0, categoryRepository.findAll().size(), "После rollback не должно остаться категории");
            assertEquals(0, publicationRepository.findAll().size(), "Некорректная публикация не должна сохраниться");
            assertEquals(
                    0L,
                    session.createSelectionQuery("select count(i) from Info i", Long.class).getSingleResult(),
                    "После rollback не должно остаться записи Info"
            );
        } finally {
            session.getTransaction().commit();
        }
    }

    @Test
    void shouldKeepPublicationInHashSetBeforeAndAfterDatabaseAssignsId() {
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();
        try {
            Author author = new Author();
            author.setNickname("hashset_author");
            author.setName("HashSet Author");
            author.setRating(BigDecimal.ONE);
            author.setFollowersCount(1);
            authorRepository.save(author);

            String url = "https://habr.com/ru/articles/hashset/";
            Publication publication = mapper.toPublicationEntity(
                    dto(url, "Set тест", 50, BigDecimal.ONE),
                    author,
                    Set.of()
            );

            Set<Publication> publications = new HashSet<>();
            assertNull(publication.getId(), "До сохранения первичный ключ должен быть null");
            publications.add(publication);
            assertTrue(publications.contains(publication), "Временная сущность должна находиться в HashSet");

            publicationRepository.save(publication);
            session.flush();
            assertNotNull(publication.getId(), "После сохранения база должна назначить ID");
            assertTrue(publications.contains(publication), "После назначения ID сущность не должна потеряться в HashSet");

            session.clear();
            Publication reloaded = publicationRepository.findByFullTextUrl(url).orElseThrow();
            assertNotSame(publication, reloaded);
            assertTrue(publications.contains(reloaded), "Эквивалентная загруженная сущность должна находиться в HashSet");
            publications.add(reloaded);
            assertEquals(1, publications.size(), "Одинаковая публикация не должна добавляться в HashSet повторно");

            transaction.commit();
        } catch (Exception exception) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw exception;
        }
    }
}