package com.slms.repository;

import com.slms.domain.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    Optional<Book> findByIsbn13(String isbn13);

    List<Book> findByCategory_Id(Long categoryId);

    long countByCategory_Id(Long categoryId);
}
