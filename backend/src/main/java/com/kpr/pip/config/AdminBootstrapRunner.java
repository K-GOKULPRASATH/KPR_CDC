package com.kpr.pip.config;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.entity.User;
import com.kpr.pip.repository.UserRepository;
import com.kpr.pip.service.KprietEmailPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent bootstrap runner provisioning {@code admin@kpriet.ac.in} when
 * {@code app.auth.admin-bootstrap-password} ({@code ADMIN_BOOTSTRAP_PASSWORD}) is configured.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapPassword;
    private final String bootstrapName;

    public AdminBootstrapRunner(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.auth.admin-bootstrap-password:}") String bootstrapPassword,
        @Value("${app.auth.admin-bootstrap-name:KPR-PIP Administrator}") String bootstrapName
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapPassword = bootstrapPassword;
        this.bootstrapName = bootstrapName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (bootstrapPassword == null || bootstrapPassword.isBlank()) {
            return;
        }
        if (bootstrapPassword.length() < 8 || bootstrapPassword.length() > 72) {
            throw new IllegalStateException(
                "app.auth.admin-bootstrap-password must be between 8 and 72 characters."
            );
        }

        if (userRepository.existsByEmailIgnoreCase(KprietEmailPolicy.ADMIN_EMAIL)) {
            return;
        }

        User admin = new User();
        admin.setName(bootstrapName != null && !bootstrapName.isBlank()
            ? bootstrapName.trim()
            : "KPR-PIP Administrator");
        admin.setEmail(KprietEmailPolicy.ADMIN_EMAIL);
        admin.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        admin.setRole(Role.ADMIN);
        admin.setDesignation(Designation.PLATFORM_ADMIN);
        admin.setDepartment(KprietEmailPolicy.ADMIN_DEPARTMENT);
        admin.setActive(true);
        userRepository.save(admin);

        log.info("Bootstrapped institutional administrator account: {}", KprietEmailPolicy.ADMIN_EMAIL);
    }
}
