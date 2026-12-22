/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.crypto;

import org.jetbrains.annotations.Nullable;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumSet;

/**
 * Privacy-preserving IP hasher using keyed HMAC-SHA256 with a server-local 256-bit secret key.
 * <p>
 * Using a local pepper prevents rainbow-table reversal of IPv4 addresses even if the database leaks,
 * while keeping deterministic matching for Smart IP Session, IP limits, and alt detection.
 */
public final class IpHasher {

    public static final String PREFIX = "hmac-sha256:";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int KEY_BYTES = 32;

    private final byte[] secretKey;

    private IpHasher(byte[] secretKey) {
        if (secretKey == null || secretKey.length < 16) {
            throw new IllegalArgumentException("IP hash secret key must be at least 16 bytes");
        }
        this.secretKey = secretKey.clone();
    }

    public static IpHasher fromSecretKey(byte[] secretKey) {
        return new IpHasher(secretKey);
    }

    /**
     * Loads an existing server-local key from {@code keyFile}, or generates and persists a new
     * 256-bit random key with restricted POSIX permissions (0600) when supported.
     */
    public static IpHasher loadOrCreate(Path keyFile) throws IOException {
        if (Files.exists(keyFile)) {
            String content = Files.readString(keyFile, StandardCharsets.UTF_8).trim();
            if (!content.isEmpty()) {
                byte[] decoded = Base64.getDecoder().decode(content);
                if (decoded.length >= 16) {
                    return new IpHasher(decoded);
                }
            }
        }

        byte[] key = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(key);
        Path parent = keyFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(keyFile, Base64.getEncoder().encodeToString(key) + "\n", StandardCharsets.UTF_8);
        try {
            Files.setPosixFilePermissions(keyFile, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE
            ));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Non-POSIX filesystems (e.g. Windows NTFS)
        }
        return new IpHasher(key);
    }

    public static boolean isHashed(@Nullable String value) {
        return value != null && value.startsWith(PREFIX);
    }

    /**
     * Returns an HMAC-SHA256 representation of {@code rawOrHashed}. Already-hashed values are
     * returned unchanged (idempotent).
     */
    public @Nullable String hash(@Nullable String rawOrHashed) {
        if (rawOrHashed == null) return null;
        String trimmed = rawOrHashed.trim();
        if (trimmed.isEmpty()) return null;
        if (isHashed(trimmed)) return trimmed;

        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretKey, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(trimmed.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable in JVM", e);
        }
    }

    /**
     * Compares a stored IP (either HMAC-hashed or legacy plaintext) against a raw current IP
     * in constant time.
     */
    public boolean matches(@Nullable String storedIp, @Nullable String rawCurrentIp) {
        if (storedIp == null || rawCurrentIp == null) return false;
        String normalizedCurrent = normalizeForComparison(storedIp, rawCurrentIp);
        if (normalizedCurrent == null) return false;
        return MessageDigest.isEqual(
                storedIp.trim().getBytes(StandardCharsets.UTF_8),
                normalizedCurrent.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Normalizes {@code rawCurrentIp} into the same representation as {@code storedIp} so policy
     * comparisons work seamlessly for both HMAC-hashed rows and legacy plaintext rows.
     */
    public @Nullable String normalizeForComparison(@Nullable String storedIp, @Nullable String rawCurrentIp) {
        if (rawCurrentIp == null) return null;
        return isHashed(storedIp) ? hash(rawCurrentIp) : rawCurrentIp;
    }
}
