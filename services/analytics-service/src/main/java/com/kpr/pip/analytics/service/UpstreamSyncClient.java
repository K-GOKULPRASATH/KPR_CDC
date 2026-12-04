package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.internal.UpstreamAttemptSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamPagedResponse;
import com.kpr.pip.analytics.dto.internal.UpstreamSubmissionSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamUserSnapshotDto;
import java.time.Instant;

/**
 * Abstraction for pulling incremental read-only snapshots from upstream microservices.
 */
public interface UpstreamSyncClient {

    UpstreamPagedResponse<UpstreamUserSnapshotDto> fetchUsers(Instant updatedSince, int page, int size);

    UpstreamPagedResponse<UpstreamAttemptSummaryDto> fetchAttempts(Instant updatedSince, int page, int size);

    UpstreamPagedResponse<UpstreamSubmissionSummaryDto> fetchSubmissions(Instant submittedSince, int page, int size);
}
