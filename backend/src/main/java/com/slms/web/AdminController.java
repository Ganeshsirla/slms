package com.slms.web;

import com.slms.domain.entity.SystemSetting;
import com.slms.dto.AdminDtos;
import com.slms.dto.CommonDtos;
import com.slms.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Administration")
@PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
public class AdminController {

    private final DashboardService dashboardService;
    private final ForecastService forecastService;
    private final ReportService reportService;
    private final SettingsService settingsService;
    private final AdminOpsService adminOpsService;

    public AdminController(DashboardService dashboardService, ForecastService forecastService,
                           ReportService reportService, SettingsService settingsService,
                           AdminOpsService adminOpsService) {
        this.dashboardService = dashboardService;
        this.forecastService = forecastService;
        this.reportService = reportService;
        this.settingsService = settingsService;
        this.adminOpsService = adminOpsService;
    }

    @GetMapping("/dashboard")
    public AdminDtos.DashboardResponse dashboard() {
        return dashboardService.dashboard();
    }

    @GetMapping("/reports/acquisitions")
    public AdminDtos.AcquisitionResponse acquisitions() {
        return forecastService.acquisitions();
    }

    @GetMapping("/reports/circulation")
    public AdminDtos.AcquisitionResponse circulation(@RequestParam(required = false) String month) {
        // The per-category monthly view doubles as the circulation report data.
        return forecastService.acquisitions();
    }

    @GetMapping("/reports/{type}/csv")
    public ResponseEntity<byte[]> csv(@PathVariable String type,
                                     @RequestParam(required = false) String month) {
        String csv = switch (type.toLowerCase()) {
            case "overdue" -> reportService.overdueLoansCsv();
            case "inventory" -> reportService.inventoryCsv();
            case "members" -> reportService.membersCsv();
            case "fines" -> reportService.finesCsv();
            case "circulation" -> reportService.circulationCsv(month);
            default -> throw com.slms.exception.ApiException.badRequest(
                    "Unknown report type. Use overdue, inventory, members, fines or circulation.");
        };
        String filename = type.toLowerCase() + "-" + java.time.LocalDate.now()
                + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/settings")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdminDtos.SettingResponse> settings() {
        return settingsService.all().stream()
                .map(s -> new AdminDtos.SettingResponse(s.getKey(), s.getValue(), s.getDescription()))
                .toList();
    }

    @PutMapping("/settings/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminDtos.SettingResponse updateSetting(@PathVariable String key,
                                                   @Valid @RequestBody AdminDtos.SettingUpdateRequest request) {
        SystemSetting saved = settingsService.update(key, request.value());
        return new AdminDtos.SettingResponse(saved.getKey(), saved.getValue(), saved.getDescription());
    }

    @GetMapping("/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public CommonDtos.PageResponse<AdminDtos.AuditEntry> audit(
            @RequestParam(required = false) String entity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return adminOpsService.audit(entity, page, size);
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public CommonDtos.PageResponse<AdminDtos.UserAdminResponse> users(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminOpsService.users(q, page, size);
    }

    @PutMapping("/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminDtos.UserAdminResponse updateRole(@PathVariable Long id,
                                                  @Valid @RequestBody AdminDtos.RoleUpdateRequest request) {
        return adminOpsService.updateRole(id, request.role());
    }

    @PostMapping("/loans/{loanId}/nudge")
    public CommonDtos.MessageResponse nudge(@PathVariable Long loanId,
                                            @Valid @RequestBody AdminDtos.NudgeRequest request) {
        return adminOpsService.nudge(loanId, request.message());
    }
}
