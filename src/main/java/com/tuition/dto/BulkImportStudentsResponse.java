package com.tuition.dto;

import java.util.List;

public record BulkImportStudentsResponse(
        int totalProcessed,
        int createdCount,
        int skippedCount,
        List<CreatedAccountInfo> createdAccounts,
        List<String> errors
) {
    public record CreatedAccountInfo(
            Long id,
            String username,
            String fullName,
            String password,
            String email,
            String phone
    ) {
    }
}
