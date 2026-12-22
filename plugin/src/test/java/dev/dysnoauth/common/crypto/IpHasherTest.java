/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.crypto;

import dev.dysnoauth.common.authorization.IpSessionPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

class IpHasherTest {

    @Test
    void hashesDeterministicallyWithPrefixAndNeverExposesRawIp() {
        byte[] key = new byte[32];
        for (int i = 0; i < key.length; i++) key[i] = (byte) (i + 1);
        IpHasher hasher = IpHasher.fromSecretKey(key);

        String hash1 = hasher.hash("182.8.99.120");
        String hash2 = hasher.hash("182.8.99.120");
        String other = hasher.hash("182.8.99.121");

        assertNotNull(hash1);
        assertTrue(IpHasher.isHashed(hash1));
        assertFalse(hash1.contains("182.8.99.120"));
        assertEquals(hash1, hash2);
        assertNotEquals(hash1, other);
        // Idempotent: hashing an already-hashed value returns the same string
        assertEquals(hash1, hasher.hash(hash1));
    }

    @Test
    void differentKeysProduceDifferentHashes() {
        byte[] keyA = new byte[32];
        byte[] keyB = new byte[32];
        keyA[0] = 1;
        keyB[0] = 2;

        String hashA = IpHasher.fromSecretKey(keyA).hash("192.168.1.10");
        String hashB = IpHasher.fromSecretKey(keyB).hash("192.168.1.10");

        assertNotEquals(hashA, hashB);
    }

    @Test
    void matchesBothHashedAndLegacyPlaintextIpsWithIpSessionPolicy() {
        byte[] key = new byte[32];
        key[0] = 42;
        IpHasher hasher = IpHasher.fromSecretKey(key);

        String rawIp = "203.0.113.55";
        String hashedIp = hasher.hash(rawIp);
        Instant now = Instant.parse("2026-12-21T12:00:00Z");
        Instant twoDaysAgo = now.minus(2, ChronoUnit.DAYS);

        assertTrue(hasher.matches(hashedIp, rawIp));
        assertFalse(hasher.matches(hashedIp, "203.0.113.99"));
        assertTrue(hasher.matches(rawIp, rawIp));

        // Hashed IP works with Smart IP Session policy
        var hashedDecision = IpSessionPolicy.evaluate(
                true, 5, false, true,
                hashedIp,
                hasher.normalizeForComparison(hashedIp, rawIp),
                twoDaysAgo, now
        );
        assertEquals(IpSessionPolicy.Decision.AUTO_LOGIN_IP_SESSION, hashedDecision);

        // Legacy plaintext IP still works seamlessly until upgraded
        var legacyDecision = IpSessionPolicy.evaluate(
                true, 5, false, true,
                rawIp,
                hasher.normalizeForComparison(rawIp, rawIp),
                twoDaysAgo, now
        );
        assertEquals(IpSessionPolicy.Decision.AUTO_LOGIN_IP_SESSION, legacyDecision);
    }

    @Test
    void loadOrCreatePersistsAndReloadsSameKey(@TempDir Path tempDir) throws Exception {
        Path keyFile = tempDir.resolve("ip-hash.key");
        IpHasher first = IpHasher.loadOrCreate(keyFile);
        IpHasher second = IpHasher.loadOrCreate(keyFile);

        assertEquals(first.hash("10.0.0.1"), second.hash("10.0.0.1"));
    }
}
