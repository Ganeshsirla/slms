package com.slms.web;

import com.slms.dto.CommonDtos;
import com.slms.dto.LoanDtos;
import com.slms.service.LoanService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans")
@Tag(name = "Circulation")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @PostMapping
    public ResponseEntity<LoanDtos.LoanResponse> issue(@Valid @RequestBody LoanDtos.IssueRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loanService.issue(request));
    }

    @PutMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public LoanDtos.ReturnResponse returnLoan(@PathVariable Long id,
                                              @RequestBody(required = false) LoanDtos.ReturnRequest request) {
        return loanService.returnLoan(id, request);
    }

    @PutMapping("/{id}/renew")
    public LoanDtos.LoanResponse renew(@PathVariable Long id) {
        return loanService.renew(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public CommonDtos.PageResponse<LoanDtos.LoanResponse> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Boolean overdueOnly,
            @RequestParam(required = false) String riskBand,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return loanService.list(status, memberId, bookId, overdueOnly, riskBand, page, size);
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public List<LoanDtos.LoanResponse> overdue() {
        return loanService.overdue();
    }

    @GetMapping("/at-risk")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public List<LoanDtos.LoanResponse> atRisk(@RequestParam(defaultValue = "20") int limit) {
        return loanService.atRisk(limit);
    }

    @GetMapping("/me")
    public List<LoanDtos.LoanResponse> mine() {
        return loanService.mine();
    }

    @GetMapping("/me/active")
    public List<LoanDtos.LoanResponse> myActive() {
        return loanService.myActive();
    }
}
