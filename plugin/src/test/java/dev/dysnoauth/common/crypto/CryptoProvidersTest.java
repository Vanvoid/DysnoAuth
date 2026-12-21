/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.crypto;

import dev.dysnoauth.api.Logger;
import dev.dysnoauth.api.crypto.HashedPassword;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CryptoProvidersTest {

    private static final Logger NO_OP_LOGGER = new Logger() {
        @Override public void info(String message) {}
        @Override public void info(String message, Throwable throwable) {}
        @Override public void warn(String message) {}
        @Override public void warn(String message, Throwable throwable) {}
        @Override public void error(String message) {}
        @Override public void error(String message, Throwable throwable) {}
        @Override public void debug(String message) {}
        @Override public void debug(String message, Throwable throwable) {}
    };

    @Test
    void argon2idHashesAndVerifiesPasswords() {
        Argon2IDCryptoProvider provider = new Argon2IDCryptoProvider(NO_OP_LOGGER);

        HashedPassword hash1 = provider.createHash("Sup3rS3cret!2026");
        HashedPassword hash2 = provider.createHash("Sup3rS3cret!2026");

        assertNotNull(hash1);
        assertNotNull(hash2);
        assertEquals("Argon-2ID", hash1.algo());
        assertNotEquals(hash1.salt(), hash2.salt());
        assertNotEquals(hash1.hash(), hash2.hash());
        assertTrue(provider.matches("Sup3rS3cret!2026", hash1));
        assertFalse(provider.matches("WrongPassword", hash1));
    }

    @Test
    void bcryptHashesAndVerifiesPasswords() {
        BCrypt2ACryptoProvider provider = new BCrypt2ACryptoProvider();

        HashedPassword hash = provider.createHash("MyFallbackPass99");

        assertNotNull(hash);
        assertEquals("BCrypt-2A", hash.algo());
        assertTrue(provider.matches("MyFallbackPass99", hash));
        assertFalse(provider.matches("IncorrectPass", hash));
    }

    @Test
    void messageDigestVerifiesLegacyHashes() {
        MessageDigestCryptoProvider provider = new MessageDigestCryptoProvider("SHA-256");

        HashedPassword hash = provider.createHash("legacy123");

        assertNotNull(hash);
        assertEquals("SHA-256", hash.algo());
        assertTrue(provider.matches("legacy123", hash));
        assertFalse(provider.matches("legacy124", hash));
    }
}
