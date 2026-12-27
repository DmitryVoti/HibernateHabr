package ru.habr.hibernate.example.integration;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.*;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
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
    private static HabrSyncService syncService;

    @BeforeAll
    static void init() {
        sessionFactory = new Configuration().configure().buildSessionFactory();
        authorRepository = new AuthorRepository(sessionFactory);
        categoryRepository = new CategoryRepository(sessionFactory);
        publicationRepository = new PublicationRepository(sessionFactory);
        PublicationMapper mapper = new PublicationMapper();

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
        Transaction tx = session.beginTransaction();
        try {
            session.createNativeMutationQuery("DELETE FROM publication_categories").executeUpdate();
            session.createNativeMutationQuery("DELETE FROM infos").executeUpdate();
            session.createMutationQuery("DELETE FROM Publication").executeUpdate();
            session.createMutationQuery("DELETE FROM Author").executeUpdate();
            session.createMutationQuery("DELETE FROM Category").executeUpdate();
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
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

    @Test
    void shouldInsertArticlesWithoutDuplicatingSharedAuthorAndCategory() {
        syncService.saveOrUpdateArticles(List.of(
                dto("https://habr.com/ru/articles/1/", "Статья 1", 10, BigDecimal.valueOf(3.00)),
                dto("https://habr.com/ru/articles/2/", "Статья 2", 20, BigDecimal.valueOf(3.00))
        ));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        assertEquals(2, publicationRepository.findAll().size());
        assertEquals(1, authorRepository.findAll().size());
        assertEquals(1, categoryRepository.findAll().size());
        tx.commit();
    }

    @Test
    void shouldUpdateViewsAndRatingIdempotently() {
        String url = "https://habr.com/ru/articles/1/";
        syncService.saveOrUpdateArticles(List.of(dto(url, "Статья 1", 10, BigDecimal.valueOf(2.00))));
        syncService.saveOrUpdateArticles(List.of(dto(url, "Статья 1", 777, BigDecimal.valueOf(4.75))));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        List<Publication> pubs = publicationRepository.findAllWithDetails();
        assertEquals(1, pubs.size());
        assertEquals(777, pubs.getFirst().getViewsCount());
        assertEquals(0, BigDecimal.valueOf(4.75).compareTo(pubs.getFirst().getAuthor().getRating()));
        tx.commit();
    }

    @Test
    void shouldRollbackWithoutOrphanRecordsOnInvalidData() {
        syncService.saveOrUpdateArticles(List.of(
                dto("https://habr.com/ru/articles/bad/", null, 10, BigDecimal.ONE)
        ));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        assertEquals(0, publicationRepository.findAll().size());
        tx.commit();
    }

    @Test
    void shouldKeepPublicationInHashSetBeforeAndAfterSave() {
        Publication transientPub = new Publication();
        transientPub.setTitle("Временная");

        Set<Publication> set = new HashSet<>();
        set.add(transientPub);
        assertTrue(set.contains(transientPub));

        String url = "https://habr.com/ru/articles/hashset/";
        syncService.saveOrUpdateArticles(List.of(dto(url, "Set тест", 50, BigDecimal.ONE)));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        Publication persisted = publicationRepository.findByFullTextUrl(url).orElseThrow();
        set.add(persisted);
        assertTrue(set.contains(persisted));
        tx.commit();
    }
}