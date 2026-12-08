package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.enums.BookStatus;
import com.slms.dto.BookDtos;
import com.slms.exception.ApiException;
import com.slms.mapper.Mappers;
import com.slms.repository.BookCopyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class CopyService {

    private final BookCopyRepository copyRepository;
    private final BookService bookService;
    private final AuditService auditService;

    public CopyService(BookCopyRepository copyRepository, BookService bookService, AuditService auditService) {
        this.copyRepository = copyRepository;
        this.bookService = bookService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BookDtos.CopyResponse> listForBook(Long bookId) {
        bookService.requireBook(bookId);
        return copyRepository.findByBook_IdOrderByAccessionNoAsc(bookId).stream()
                .map(Mappers::copy)
                .toList();
    }

    @Transactional
    public BookDtos.CopyResponse add(Long bookId, BookDtos.CopyRequest request) {
        Book book = bookService.requireBook(bookId);
        String accession = request.accessionNo().trim().toUpperCase();
        copyRepository.findByAccessionNoIgnoreCase(accession).ifPresent(existing -> {
            throw ApiException.conflict("Accession number " + accession + " already exists");
        });
        BookCopy copy = new BookCopy();
        copy.setAccessionNo(accession);
        copy.setBook(book);
        copy.setShelf(request.shelf());
        copy.setCondition(request.condition() == null || request.condition().isBlank()
                ? "GOOD" : request.condition());
        copy.setStatus(request.status() != null && request.status() != BookStatus.ON_LOAN
                ? request.status() : BookStatus.AVAILABLE);
        BookCopy saved = copyRepository.save(copy);
        auditService.record("COPY_ADDED", "BookCopy", saved.getId(), null,
                Map.of("accessionNo", saved.getAccessionNo(), "bookId", bookId));
        return Mappers.copy(saved);
    }

    /**
     * Only status changes that do not contradict an active loan are accepted
     * here; a copy on loan must be returned through the circulation endpoint.
     */
    @Transactional
    public BookDtos.CopyResponse update(Long copyId, BookDtos.CopyRequest request) {
        BookCopy copy = copyRepository.findById(copyId)
                .orElseThrow(() -> ApiException.notFound("Copy not found"));
        if (copy.getStatus() == BookStatus.ON_LOAN) {
            throw ApiException.conflict("This copy is on loan. Process the return before editing it.");
        }
        if (request.shelf() != null) {
            copy.setShelf(request.shelf());
        }
        if (request.condition() != null && !request.condition().isBlank()) {
            copy.setCondition(request.condition());
        }
        if (request.status() != null) {
            if (request.status() == BookStatus.AVAILABLE && copy.getStatus() == BookStatus.RESERVED) {
                throw ApiException.conflict("This copy is held for a reservation; release the hold first.");
            }
            copy.setStatus(request.status());
        }
        BookCopy saved = copyRepository.save(copy);
        auditService.record("COPY_UPDATED", "BookCopy", copyId, null,
                Map.of("status", saved.getStatus().name(), "condition", saved.getCondition()));
        return Mappers.copy(saved);
    }
}
