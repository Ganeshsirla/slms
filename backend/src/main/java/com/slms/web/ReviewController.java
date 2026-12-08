package com.slms.web;

import com.slms.dto.BookDtos;
import com.slms.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/books/{bookId}/reviews")
@Tag(name = "Reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public List<BookDtos.ReviewResponse> list(@PathVariable Long bookId) {
        return reviewService.forBook(bookId);
    }

    @PostMapping
    public ResponseEntity<BookDtos.ReviewResponse> submit(@PathVariable Long bookId,
                                                          @Valid @RequestBody BookDtos.ReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.submit(bookId, request));
    }
}
