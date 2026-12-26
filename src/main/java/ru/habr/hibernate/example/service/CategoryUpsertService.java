package ru.habr.hibernate.example.service;

import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.CategoryRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CategoryUpsertService {

    private final CategoryRepository categoryRepository;
    private final PublicationMapper publicationMapper;

    public CategoryUpsertService(CategoryRepository categoryRepository, PublicationMapper publicationMapper) {
        this.categoryRepository = categoryRepository;
        this.publicationMapper = publicationMapper;
    }

    public Set<Category> upsertAll(List<ParsedPublicationDto.ParsedCategoryDto> dtos) {
        Set<Category> result = new HashSet<>();
        if (dtos == null) {
            return result;
        }
        for (ParsedPublicationDto.ParsedCategoryDto dto : dtos) {
            Category category = categoryRepository.findBySlug(dto.slug())
                    .map(existing -> {
                        publicationMapper.updateCategoryEntity(existing, dto);
                        return categoryRepository.update(existing);
                    })
                    .orElseGet(() -> {
                        Category created = publicationMapper.toCategoryEntity(dto);
                        return categoryRepository.save(created);
                    });
            result.add(category);
        }
        return result;
    }
}