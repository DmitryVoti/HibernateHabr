package ru.habr.hibernate.example.service;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.PublicationRepository;

import java.util.List;
import java.util.Set;

@Slf4j
@AllArgsConstructor
public class HabrSyncService {

    private final SessionFactory sessionFactory;
    private final AuthorUpsertService authorUpsertService;
    private final CategoryUpsertService categoryUpsertService;
    private final PublicationRepository publicationRepository;
    private final PublicationMapper publicationMapper;

    public void saveOrUpdateArticles(List<ParsedPublicationDto> articles) {
        for (ParsedPublicationDto dto : articles) {
            saveOrUpdateSingleArticle(dto);
        }
    }

    private void saveOrUpdateSingleArticle(ParsedPublicationDto dto) {
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();
        try {
            Author author = authorUpsertService.upsert(dto.author());
            Set<Category> categories = categoryUpsertService.upsertAll(dto.categories());

            publicationRepository.findByFullTextUrl(dto.fullTextUrl())
                    .ifPresentOrElse(
                            existing -> publicationMapper.updatePublicationEntity(existing, dto, author, categories),
                            () -> {
                                Publication created = publicationMapper.toPublicationEntity(dto, author, categories);
                                publicationRepository.save(created);
                            }
                    );

            transaction.commit();
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) {
                transaction.rollback();
            }
            log.error("Ошибка при синхронизации статьи [{}]: {}", dto.fullTextUrl(), e.getMessage(), e);
        }
    }
}