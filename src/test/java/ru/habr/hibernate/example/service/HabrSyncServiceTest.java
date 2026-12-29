package ru.habr.hibernate.example.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto.ParsedCategoryDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.PublicationRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HabrSyncServiceTest {

    @Mock private SessionFactory sessionFactory;
    @Mock private Session session;
    @Mock private Transaction transaction;
    @Mock private AuthorUpsertService authorUpsertService;
    @Mock private CategoryUpsertService categoryUpsertService;
    @Mock private PublicationRepository publicationRepository;

    @Spy private PublicationMapper publicationMapper = new PublicationMapper();

    private HabrSyncService syncService;

    @BeforeEach
    void setUp() {
        when(sessionFactory.getCurrentSession()).thenReturn(session);
        when(session.beginTransaction()).thenReturn(transaction);

        syncService = new HabrSyncService(
                sessionFactory,
                authorUpsertService,
                categoryUpsertService,
                publicationRepository,
                publicationMapper
        );
    }

    private ParsedPublicationDto sampleDto(String url, int views) {
        return new ParsedPublicationDto(
                "Статья",
                LocalDateTime.of(2026, 12, 24, 12, 0),
                4,
                views,
                "Превью",
                null,
                url,
                new ParsedAuthorDto("dev1", "Dev", BigDecimal.ONE, 1),
                List.of(new ParsedCategoryDto("java", "Java"))
        );
    }

    private void stubUpserts(ParsedPublicationDto dto) {
        when(authorUpsertService.upsert(dto.author())).thenReturn(new Author());
        when(categoryUpsertService.upsertAll(dto.categories())).thenReturn(Set.of(new Category()));
    }

    @Test
    void shouldSaveNewPublicationAndCommitTransaction() {
        ParsedPublicationDto dto = sampleDto("https://habr.com/ru/articles/10/", 100);
        stubUpserts(dto);
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(sessionFactory).getCurrentSession();
        verify(session).beginTransaction();
        verify(authorUpsertService).upsert(dto.author());
        verify(categoryUpsertService).upsertAll(dto.categories());
        verify(publicationRepository).save(any(Publication.class));
        verify(transaction).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void shouldUpdateExistingPublicationWithoutCreatingDuplicate() {
        ParsedPublicationDto dto = sampleDto("https://habr.com/ru/articles/10/", 250);
        Publication existing = new Publication();
        existing.setId(5L);
        stubUpserts(dto);
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.of(existing));

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(authorUpsertService).upsert(dto.author());
        verify(categoryUpsertService).upsertAll(dto.categories());
        verify(publicationRepository, never()).save(any());
        verify(publicationMapper).updatePublicationEntity(eq(existing), eq(dto), any(), any());
        verify(transaction).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void shouldRollbackTransactionWhenSavingPublicationFails() {
        ParsedPublicationDto dto = sampleDto("https://habr.com/ru/articles/10/", 250);
        stubUpserts(dto);
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());
        doThrow(new RuntimeException("Ошибка сохранения публикации"))
                .when(publicationRepository).save(any(Publication.class));
        when(transaction.isActive()).thenReturn(true);

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(authorUpsertService).upsert(dto.author());
        verify(categoryUpsertService).upsertAll(dto.categories());
        verify(publicationRepository).save(any(Publication.class));
        verify(transaction).rollback();
        verify(transaction, never()).commit();
    }
}
