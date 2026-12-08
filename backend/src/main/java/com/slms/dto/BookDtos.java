package com.slms.dto;

import com.slms.domain.enums.BookStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;

public final class BookDtos {

    private BookDtos() {
    }

    public record BookRequest(
            @NotBlank(message = "Title is required") @Size(max = 255) String title,
            @Size(max = 255) String subtitle,
            @NotBlank(message = "At least one author is required") @Size(max = 500) String authors,
            @Pattern(regexp = "^$|^(97[89])?\\d{9}[\\dXx]$", message = "ISBN must be a valid ISBN-10 or ISBN-13")
            String isbn13,
            @Size(max = 160) String publisher,
            @Min(1400) @Max(2100) Integer publishYear,
            @Size(max = 40) String language,
            @Min(1) @Max(20000) Integer pages,
            @NotNull(message = "Category is required") Long categoryId,
            @Size(max = 5000) String description,
            @Size(max = 500) String coverUrl,
            @Size(max = 500) String tags
    ) {
    }

    public record BookResponse(
            Long id, String isbn13, String title, String subtitle, String authors, String publisher,
            Integer publishYear, String language, Integer pages, Long categoryId, String categoryName,
            String description, String coverUrl, String tags, double avgRating, int ratingCount,
            long totalCopies, long availableCopies
    ) {
    }

    public record SearchHit(BookResponse book, double score, List<String> matchedTerms) {
    }

    public record SearchResponse(List<SearchHit> hits, long total, int page, int size, int totalPages,
                                 List<String> queryTerms, List<String> expandedTerms) {
    }

    public record CopyRequest(
            @NotBlank(message = "Accession number is required") @Size(max = 40) String accessionNo,
            @Size(max = 40) String shelf,
            @Size(max = 40) String condition,
            BookStatus status
    ) {
    }

    public record CopyResponse(Long id, String accessionNo, Long bookId, String bookTitle,
                               String shelf, String condition, BookStatus status) {
    }

    public record CategoryResponse(Long id, String name, long bookCount) {
    }

    public record ReviewRequest(
            @NotNull @Min(value = 1, message = "Rating must be 1-5") @Max(value = 5, message = "Rating must be 1-5") Integer rating,
            @Size(max = 1000) String comment
    ) {
    }

    public record ReviewResponse(Long id, Long bookId, String memberName, int rating, String comment,
                                 LocalDateTime createdAt) {
    }

    public record IsbnLookupResponse(boolean found, String source, String isbn13, String title, String subtitle,
                                     String authors, String publisher, Integer publishYear, Integer pages,
                                     String language, String coverUrl, String description) {
    }

    public record BookFilter(Long categoryId, String author, String language, Integer yearFrom, Integer yearTo,
                             Boolean availableOnly, String sort) {
    }
}
