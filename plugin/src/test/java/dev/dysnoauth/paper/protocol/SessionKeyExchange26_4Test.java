/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.protocol;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PublicKey;
import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SessionKeyExchange26_4Test {

    @Test
    void serverAndClientDeriveIdenticalKeysAndCiphersRoundTrip() throws Exception {
        SecureRandom random = new SecureRandom();
        KeyPair serverPair = SessionKeyExchange26_4.generateKeyPair(random);
        KeyPair clientPair = SessionKeyExchange26_4.generateKeyPair(random);
        long salt = 0x123456789ABCDEF0L;

        PublicKey parsedClientPub = SessionKeyExchange26_4.parsePublicKey(clientPair.getPublic().getEncoded());
        PublicKey parsedServerPub = SessionKeyExchange26_4.parsePublicKey(serverPair.getPublic().getEncoded());

        var serverKeys = SessionKeyExchange26_4.deriveServerSide(
                serverPair, "server", parsedClientPub, "PlayerOne", 778, salt, true
        );
        var clientKeys = SessionKeyExchange26_4.deriveClientSide(
                clientPair, "server", parsedServerPub, "PlayerOne", 778, salt, true
        );

        assertEquals(40, serverKeys.serverId().length());
        assertEquals(serverKeys.serverId(), clientKeys.serverId());
        assertArrayEquals(serverKeys.integrityDigest(), clientKeys.integrityDigest());
        assertArrayEquals(serverKeys.serverToClient().getEncoded(), clientKeys.serverToClient().getEncoded());
        assertArrayEquals(serverKeys.clientToServer().getEncoded(), clientKeys.clientToServer().getEncoded());
        assertArrayEquals(serverKeys.serverToClientIv(), clientKeys.serverToClientIv());
        assertArrayEquals(serverKeys.clientToServerIv(), clientKeys.clientToServerIv());

        Cipher serverEnc = Cipher.getInstance("AES/CFB8/NoPadding");
        serverEnc.init(Cipher.ENCRYPT_MODE, serverKeys.serverToClient(), new IvParameterSpec(serverKeys.serverToClientIv()));

        Cipher clientDec = Cipher.getInstance("AES/CFB8/NoPadding");
        clientDec.init(Cipher.DECRYPT_MODE, clientKeys.serverToClient(), new IvParameterSpec(clientKeys.serverToClientIv()));

        byte[] payload = "Minecraft 26.4 encrypted login check".getBytes(StandardCharsets.UTF_8);
        byte[] ciphertext = serverEnc.update(payload);
        byte[] decrypted = clientDec.update(ciphertext);
        assertArrayEquals(payload, decrypted);

        var tamperedKeys = SessionKeyExchange26_4.deriveServerSide(
                serverPair, "server", parsedClientPub, "Imposter", 778, salt, true
        );
        assertFalse(java.security.MessageDigest.isEqual(tamperedKeys.integrityDigest(), clientKeys.integrityDigest()));
    }
}
