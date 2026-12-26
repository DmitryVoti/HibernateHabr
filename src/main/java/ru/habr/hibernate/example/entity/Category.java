package ru.habr.hibernate.example.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slug", length = 128, nullable = false, unique = true)
    private String slug;

    @Column(name = "title", length = 128, nullable = false)
    private String title;

    @ManyToMany(mappedBy = "categories")
    private Set<Publication> publications = new HashSet<>();

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Category category = (Category) o;
        return slug != null && Objects.equals(slug, category.slug);
    }

    @Override
    public int hashCode() {
        return slug != null ? Objects.hash(slug) : System.identityHashCode(this);
    }
}