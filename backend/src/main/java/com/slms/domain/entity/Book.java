package com.slms.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "books")
@Getter
@Setter
@NoArgsConstructor
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 13, unique = true)
    private String isbn13;

    @Column(nullable = false)
    private String title;

    private String subtitle;

    /** Comma-separated author names (kept simple; a join table adds no demo value). */
    @Column(nullable = false, length = 500)
    private String authors;

    @Column(length = 160)
    private String publisher;

    @Column(name = "publish_year")
    private Integer publishYear;

    @Column(nullable = false, length = 40)
    private String language = "English";

    private Integer pages;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(length = 500)
    private String tags;

    @Column(name = "avg_rating", nullable = false)
    private double avgRating = 0.0;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount = 0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Text blob used by the content-based recommender and the search ranker. */
    public String searchableText() {
        return String.join(" ",
                nullSafe(title), nullSafe(subtitle), nullSafe(authors),
                nullSafe(category != null ? category.getName() : null),
                nullSafe(description), nullSafe(tags));
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
