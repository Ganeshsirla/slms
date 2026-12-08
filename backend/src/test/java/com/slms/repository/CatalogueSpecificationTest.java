package com.slms.repository;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.Category;
import com.slms.domain.enums.BookStatus;
import com.slms.dto.BookDtos;
import com.slms.service.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class CatalogueSpecificationTest {

    @Autowired
    private BookRepository bookRepository;
    @Autowired
    private BookCopyRepository copyRepository;
    @Autowired
    private CategoryRepository categoryRepository;

    private Book book(String title, String tags) {
        Category category = categoryRepository.findByNameIgnoreCase("Computer Science")
                .orElseGet(() -> categoryRepository.save(new Category("Computer Science")));
        Book book = new Book();
        book.setTitle(title);
        book.setAuthors("Test Author");
        book.setCategory(category);
        book.setTags(tags);
        book.setLanguage("English");
        book.setCreatedAt(LocalDateTime.now());
        return bookRepository.save(book);
    }

    @Test
    void availableOnlyFilterUsesSubqueryAndExcludesBorrowedCopies() {
        Book available = book("Operating Systems", "os, kernel");
        Book borrowed = book("Computer Networks", "networking");
        BookCopy onLoan = new BookCopy();
        onLoan.setAccessionNo("SLMS-T-001");
        onLoan.setBook(borrowed);
        onLoan.setStatus(BookStatus.ON_LOAN);
        copyRepository.save(onLoan);
        BookCopy free = new BookCopy();
        free.setAccessionNo("SLMS-T-002");
        free.setBook(available);
        free.setStatus(BookStatus.AVAILABLE);
        copyRepository.save(free);

        BookService service = new BookService(bookRepository, copyRepository, categoryRepository, null);
        BookDtos.BookFilter filter = new BookDtos.BookFilter(null, null, null, null, null, true, null);

        Page<Book> page = bookRepository.findAll(service.filterSpec(filter, List.of()),
                PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Operating Systems");
    }

    @Test
    void tokenFilterMatchesTitleOrTags() {
        book("Operating Systems", "os, kernel");
        book("Marketing Management", "branding");

        BookService service = new BookService(bookRepository, copyRepository, categoryRepository, null);
        BookDtos.BookFilter filter = new BookDtos.BookFilter(null, null, null, null, null, null, null);

        List<Book> matches = bookRepository.findAll(service.filterSpec(filter, List.of("kernel")));

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).getTitle()).isEqualTo("Operating Systems");
    }
}
