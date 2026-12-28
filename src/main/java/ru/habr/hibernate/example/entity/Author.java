package ru.habr.hibernate.example.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "authors")
@Getter
@Setter
@NoArgsConstructor
public class Author {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nickname", length = 64, nullable = false, unique = true)
    private String nickname;

    @Column(name = "name", length = 128, nullable = false)
    private String name;

    @Column(name = "rating", precision = 10, scale = 2)
    private BigDecimal rating;

    @Column(name = "followers_count")
    private Integer followersCount;

    @OneToMany(mappedBy = "author", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Publication> publications = new ArrayList<>();

    // Задание 1: методы синхронизации связи
    public void addPublication(Publication publication) {
        if (publication == null) {
            return;
        }
        publications.add(publication);
        publication.setAuthor(this);
    }

    public void removePublication(Publication publication) {
        if (publication == null) {
            return;
        }
        publications.remove(publication);
        publication.setAuthor(null);
    }

    // Задание 2: equals и hashCode
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Author author = (Author) o;
        return nickname != null && Objects.equals(nickname, author.nickname);
    }

    @Override
    public int hashCode() {
        return nickname != null ? Objects.hash(nickname) : System.identityHashCode(this);
    }
}