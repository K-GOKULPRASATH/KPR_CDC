package com.kpr.pip.controller;

import com.kpr.pip.dto.response.InternalUserSnapshotResponse;
import com.kpr.pip.dto.response.PagedResponse;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Service-to-service read-only user directory endpoint guarded by {@code InternalApiKeyFilter}.
 */
@RestController
@RequestMapping("/api/v1/auth/internal")
@PreAuthorize("hasRole('INTERNAL')")
public class InternalUserDirectoryController {

    private final UserRepository userRepository;

    public InternalUserDirectoryController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public ResponseEntity<PagedResponse<InternalUserSnapshotResponse>> listUsers(
        @RequestParam(required = false) Instant updatedSince,
        @RequestParam(required = false) Role role,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "200") int size
    ) {
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(500, Math.max(1, size)),
            Sort.by(Sort.Direction.ASC, "updatedAt").and(Sort.by(Sort.Direction.ASC, "id"))
        );

        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (updatedSince != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("updatedAt"), updatedSince));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<InternalUserSnapshotResponse> mapped = userRepository.findAll(spec, pageable)
            .map(user -> new InternalUserSnapshotResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getDesignation(),
                user.getDepartment(),
                user.getPassingYear(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt()
            ));
        return ResponseEntity.ok(PagedResponse.from(mapped));
    }
}
