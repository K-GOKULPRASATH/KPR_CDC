package com.kpr.pip.analytics.service;

import com.kpr.pip.analytics.dto.internal.UpstreamAttemptSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamPagedResponse;
import com.kpr.pip.analytics.dto.internal.UpstreamSubmissionSummaryDto;
import com.kpr.pip.analytics.dto.internal.UpstreamUserSnapshotDto;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class RestClientUpstreamSyncClient implements UpstreamSyncClient {

    private static final String INTERNAL_API_KEY_HEADER = "X-Internal-Api-Key";

    private static final ParameterizedTypeReference<UpstreamPagedResponse<UpstreamUserSnapshotDto>> USER_PAGE_TYPE =
        new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<UpstreamPagedResponse<UpstreamAttemptSummaryDto>> ATTEMPT_PAGE_TYPE =
        new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<UpstreamPagedResponse<UpstreamSubmissionSummaryDto>> SUBMISSION_PAGE_TYPE =
        new ParameterizedTypeReference<>() {};

    private final AnalyticsProperties properties;
    private final RestClient restClient;

    public RestClientUpstreamSyncClient(AnalyticsProperties properties) {
        this.properties = properties;
        HttpClient jdkClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()))
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(jdkClient);
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMs()));
        this.restClient = RestClient.builder()
            .requestFactory(requestFactory)
            .build();
    }

    @Override
    public UpstreamPagedResponse<UpstreamUserSnapshotDto> fetchUsers(Instant updatedSince, int page, int size) {
        URI uri = UriComponentsBuilder.fromUriString(properties.getAuthServiceUrl() + "/api/v1/auth/internal/users")
            .queryParam("role", "STUDENT")
            .queryParam("page", page)
            .queryParam("size", size)
            .queryParamIfPresent("updatedSince", Optional.ofNullable(updatedSince))
            .build()
            .toUri();
        return getPaged(uri, USER_PAGE_TYPE);
    }

    @Override
    public UpstreamPagedResponse<UpstreamAttemptSummaryDto> fetchAttempts(Instant updatedSince, int page, int size) {
        URI uri = UriComponentsBuilder.fromUriString(
                properties.getAptitudeServiceUrl() + "/api/v1/aptitude/internal/summary/attempts"
            )
            .queryParam("page", page)
            .queryParam("size", size)
            .queryParamIfPresent("updatedSince", Optional.ofNullable(updatedSince))
            .build()
            .toUri();
        return getPaged(uri, ATTEMPT_PAGE_TYPE);
    }

    @Override
    public UpstreamPagedResponse<UpstreamSubmissionSummaryDto> fetchSubmissions(
        Instant submittedSince,
        int page,
        int size
    ) {
        URI uri = UriComponentsBuilder.fromUriString(
                properties.getCompilerServiceUrl() + "/api/v1/compiler/internal/summary/submissions"
            )
            .queryParam("page", page)
            .queryParam("size", size)
            .queryParamIfPresent("submittedSince", Optional.ofNullable(submittedSince))
            .build()
            .toUri();
        return getPaged(uri, SUBMISSION_PAGE_TYPE);
    }

    private <T> UpstreamPagedResponse<T> getPaged(
        URI uri,
        ParameterizedTypeReference<UpstreamPagedResponse<T>> responseType
    ) {
        String apiKey = properties.getInternalApiKey();
        if (apiKey.isEmpty()) {
            throw new IllegalStateException("INTERNAL_API_KEY is not configured for upstream sync.");
        }
        UpstreamPagedResponse<T> body = restClient.get()
            .uri(uri)
            .header(INTERNAL_API_KEY_HEADER, apiKey)
            .retrieve()
            .body(responseType);
        if (body == null) {
            throw new IllegalStateException("Upstream service returned empty response body for " + uri);
        }
        return body;
    }
}
