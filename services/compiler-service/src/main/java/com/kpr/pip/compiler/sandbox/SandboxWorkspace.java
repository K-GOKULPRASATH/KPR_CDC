package com.kpr.pip.compiler.sandbox;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Manages ephemeral per-execution directories and sweeps orphaned temp folders on startup.
 */
@Component
public class SandboxWorkspace {

    private static final Logger log = LoggerFactory.getLogger(SandboxWorkspace.class);

    private final Path rootDir;

    public SandboxWorkspace(SandboxProperties properties) {
        this.rootDir = properties.resolvedWorkspaceRoot();
    }

    /**
     * Ensures the sandbox root directory exists and cleans up any leftover run folders from crashes/restarts.
     */
    @PostConstruct
    public void cleanupOrphanedWorkspaces() {
        try {
            Files.createDirectories(rootDir);
            try (Stream<Path> children = Files.list(rootDir)) {
                children.forEach(this::deleteRecursivelyQuietly);
            }
        } catch (IOException ex) {
            log.warn("Failed to sweep sandbox workspace root {}: {}", rootDir, ex.getMessage());
        }
    }

    /**
     * Creates an isolated workspace folder for a single compilation/execution lifecycle.
     */
    public Path createSessionDir() throws IOException {
        Files.createDirectories(rootDir);
        Path sessionDir = rootDir.resolve("run-" + UUID.randomUUID());
        return Files.createDirectory(sessionDir);
    }

    /**
     * Recursively removes a session workspace directory without throwing on cleanup errors.
     */
    public void deleteRecursivelyQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ex) {
                    log.debug("Could not delete sandbox path {}: {}", path, ex.getMessage());
                }
            });
        } catch (IOException ex) {
            log.debug("Failed walking sandbox cleanup dir {}: {}", dir, ex.getMessage());
        }
    }
}
