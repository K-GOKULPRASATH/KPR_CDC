package com.kpr.pip.service;

import com.kpr.pip.entity.RefreshToken;
import com.kpr.pip.entity.User;
import com.kpr.pip.exception.AccountDisabledException;
import com.kpr.pip.exception.InvalidTokenException;
import com.kpr.pip.exception.TokenReuseDetectedException;
import com.kpr.pip.repository.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default implementation of {@link RefreshTokenService} using 256-bit {@link SecureRandom} opaque tokens,
 * SHA-256 hex digest storage, and family-wide revocation on token reuse.
 */
@Service
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenServiceImpl.class);
    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final HexFormat HEX_FORMAT = HexFormat.of();

    private final RefreshTokenRepository refreshTokenRepository;
    private final long refreshExpirationMs;

    public RefreshTokenServiceImpl(
        RefreshTokenRepository refreshTokenRepository,
        @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @Override
    @Transactional
    public IssuedRefreshToken issueNewFamily(User user) {
        Objects.requireNonNull(user, "user must not be null");
        return createAndPersistToken(user, UUID.randomUUID(), Instant.now());
    }

    @Override
    @Transactional(noRollbackFor = {
        TokenReuseDetectedException.class,
        InvalidTokenException.class,
        AccountDisabledException.class
    })
    public RotatedRefreshToken rotateToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw InvalidTokenException.invalid("Refresh token is invalid.");
        }

        String tokenHash = hashToken(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> InvalidTokenException.invalid("Refresh token is invalid."));

        Instant now = Instant.now();
        User user = existing.getUser();

        if (existing.isRevoked()) {
            refreshTokenRepository.revokeAllActiveByFamilyId(existing.getFamilyId(), now);
            log.warn(
                "Refresh token reuse detected: userId={}, familyId={}, tokenId={}",
                user.getId(),
                existing.getFamilyId(),
                existing.getId()
            );
            throw new TokenReuseDetectedException();
        }

        if (!existing.getExpiresAt().isAfter(now)) {
            existing.setRevoked(true);
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw InvalidTokenException.expired("Refresh token has expired.");
        }

        if (!user.isActive()) {
            refreshTokenRepository.revokeAllActiveByFamilyId(existing.getFamilyId(), now);
            log.warn(
                "Refresh rejected for disabled account: userId={}, familyId={}",
                user.getId(),
                existing.getFamilyId()
            );
            throw new AccountDisabledException();
        }

        IssuedRefreshToken successor = createAndPersistToken(user, existing.getFamilyId(), now);
        existing.setRevoked(true);
        existing.setRevokedAt(now);
        existing.setReplacedByTokenId(successor.entity().getId());
        refreshTokenRepository.save(existing);

        return new RotatedRefreshToken(successor.rawToken(), user);
    }

    @Override
    @Transactional
    public void revokeToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }

        String tokenHash = hashToken(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevoked(true);
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    private IssuedRefreshToken createAndPersistToken(User user, UUID familyId, Instant now) {
        String rawToken = generateRawToken();

        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hashToken(rawToken));
        token.setFamilyId(familyId);
        token.setExpiresAt(now.plusMillis(refreshExpirationMs));
        token.setRevoked(false);

        RefreshToken saved = refreshTokenRepository.save(token);
        return new IssuedRefreshToken(rawToken, saved);
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(bytes);
        return BASE64_URL_ENCODER.encodeToString(bytes);
    }

    private static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HEX_FORMAT.formatHex(hashBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", ex);
        }
    }
}
