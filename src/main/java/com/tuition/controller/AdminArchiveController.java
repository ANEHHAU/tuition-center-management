package com.tuition.controller;

import com.tuition.dto.PageResponse;
import com.tuition.entity.FinancialArchive;
import com.tuition.service.ArchiveService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/archives")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminArchiveController {

    private final ArchiveService archiveService;

    @GetMapping
    public PageResponse<FinancialArchive> getArchives(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) Integer fiscalYear,
            @RequestParam(required = false) Integer fiscalMonth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return archiveService.searchArchives(entityType, fiscalYear, fiscalMonth, page, size);
    }
}
