package com.slms.web;

import com.slms.dto.AdminDtos;
import com.slms.dto.CommonDtos;
import com.slms.service.MemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/members")
@Tag(name = "Members")
@PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public CommonDtos.PageResponse<AdminDtos.MemberAdminResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String tier,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return memberService.list(q, status, tier, page, size);
    }

    @GetMapping("/pending")
    public List<AdminDtos.MemberAdminResponse> pending() {
        return memberService.pending();
    }

    @GetMapping("/{id}")
    public AdminDtos.MemberAdminResponse get(@PathVariable Long id) {
        return memberService.get(id);
    }

    @PutMapping("/{id}/approve")
    public AdminDtos.MemberAdminResponse approve(@PathVariable Long id,
                                                 @RequestBody(required = false) AdminDtos.ApproveRequest request) {
        return memberService.approve(id, request == null
                ? new AdminDtos.ApproveRequest(null, null, null) : request);
    }

    @PutMapping("/{id}")
    public AdminDtos.MemberAdminResponse update(@PathVariable Long id,
                                                @Valid @RequestBody AdminDtos.MemberUpdateRequest request) {
        return memberService.update(id, request);
    }
}
