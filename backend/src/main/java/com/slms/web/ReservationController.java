package com.slms.web;

import com.slms.dto.ReservationDtos;
import com.slms.service.ReservationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationDtos.ReservationResponse> create(
            @Valid @RequestBody ReservationDtos.CreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.create(request.bookId()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable Long id) {
        reservationService.cancel(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public List<ReservationDtos.ReservationResponse> mine() {
        return reservationService.mine();
    }

    @GetMapping("/book/{bookId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public List<ReservationDtos.ReservationResponse> queue(@PathVariable Long bookId) {
        return reservationService.queueFor(bookId);
    }
}
