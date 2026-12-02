package com.kpr.pip.aptitude.dto.response;

import java.util.List;
import java.util.UUID;

public record BulkImportResponse(
    int importedCount,
    List<UUID> questionIds
) {
}
