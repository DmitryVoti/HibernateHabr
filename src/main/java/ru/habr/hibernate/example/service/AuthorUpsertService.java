package ru.habr.hibernate.example.service;

import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;

public class AuthorUpsertService {

    private final AuthorRepository authorRepository;
    private final PublicationMapper publicationMapper;

    public AuthorUpsertService(AuthorRepository authorRepository, PublicationMapper publicationMapper) {
        this.authorRepository = authorRepository;
        this.publicationMapper = publicationMapper;
    }

    public Author upsert(ParsedPublicationDto.ParsedAuthorDto dto) {
        return authorRepository.findByNickname(dto.nickname())
                .map(existing -> {
                    publicationMapper.updateAuthorEntity(existing, dto);
                    return authorRepository.update(existing);
                })
                .orElseGet(() -> {
                    Author created = publicationMapper.toAuthorEntity(dto);
                    return authorRepository.save(created);
                });
    }
}