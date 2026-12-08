package com.slms.web;

import com.slms.dto.CommonDtos;
import com.slms.dto.FineDtos;
import com.slms.service.FineService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fines")
@Tag(name = "Fines")
public class FineController {

    private final FineService fineService;

    public FineController(FineService fineService) {
        this.fineService = fineService;
    }

    @GetMapping("/me")
    public List<FineDtos.FineResponse> mine() {
        return fineService.mine();
    }

    @GetMapping("/me/summary")
    public FineDtos.FineSummary mySummary() {
        return fineService.mySummary();
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public CommonDtos.PageResponse<FineDtos.FineResponse> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fineService.list(status, page, size);
    }

    @PutMapping("/{id}/settle")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public FineDtos.FineResponse settle(@PathVariable Long id,
                                        @RequestBody(required = false) FineDtos.SettleRequest request) {
        return fineService.settle(id, request == null ? null : request.method());
    }

    @PutMapping("/{id}/waive")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public FineDtos.FineResponse waive(@PathVariable Long id,
                                       @Valid @RequestBody FineDtos.WaiveRequest request) {
        return fineService.waive(id, request.note());
    }
}
