package ru.habr.hibernate.example.mapper;

import ru.habr.hibernate.example.dto.ParsedAuthorDto;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Info;
import ru.habr.hibernate.example.entity.Publication;

import java.util.Set;

public class PublicationMapper {

    public Author toAuthorEntity(ParsedAuthorDto dto) {
        Author author = new Author();
        author.setNickname(dto.nickname());
        updateAuthorEntity(author, dto);
        return author;
    }

    public void updateAuthorEntity(Author author, ParsedAuthorDto dto) {
        if (dto.name() != null) {
            author.setName(dto.name());
        }
        if (dto.rating() != null) {
            author.setRating(dto.rating());
        }
        if (dto.followersCount() != null) {
            author.setFollowersCount(dto.followersCount());
        }
    }

    public Category toCategoryEntity(ParsedPublicationDto.ParsedCategoryDto dto) {
        Category category = new Category();
        category.setSlug(dto.slug());
        updateCategoryEntity(category, dto);
        return category;
    }

    public void updateCategoryEntity(Category category, ParsedPublicationDto.ParsedCategoryDto dto) {
        if (dto.title() != null) {
            category.setTitle(dto.title());
        }
    }

    public Publication toPublicationEntity(
            ParsedPublicationDto dto,
            Author author,
            Set<Category> categories
    ) {
        Publication publication = new Publication();
        Info info = new Info();
        info.setFullTextUrl(dto.fullTextUrl());
        info.setImageUrl(dto.imageUrl());
        publication.setInfo(info);

        updatePublicationEntity(publication, dto, author, categories);
        return publication;
    }

    public void updatePublicationEntity(
            Publication publication,
            ParsedPublicationDto dto,
            Author author,
            Set<Category> categories
    ) {
        publication.setTitle(dto.title());
        publication.setPublishedAt(dto.publishedAt());
        publication.setReadingTime(dto.readingTime());
        publication.setViewsCount(dto.viewsCount());
        publication.setPreviewText(dto.previewText());
        publication.setAuthor(author);

        Info info = publication.getInfo();
        if (info == null) {
            info = new Info();
            info.setFullTextUrl(dto.fullTextUrl());
            publication.setInfo(info);
        }
        info.setImageUrl(dto.imageUrl());

        publication.getCategories().clear();
        if (categories != null) {
            for (Category category : categories) {
                publication.addCategory(category);
            }
        }
    }
}