/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.protocol;

import com.google.common.primitives.Bytes;
import com.google.common.primitives.Ints;
import com.google.common.primitives.Longs;

import javax.crypto.KDF;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.NamedParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Random;

/**
 * Implements Minecraft 26.4+ X25519 key exchange, HKDF-SHA256 key derivation,
 * HMAC-SHA256 integrity/auth digests, and directional AES-CFB8 keys/IVs.
 */
public final class SessionKeyExchange26_4 {

    private static final String KEY_ALGORITHM = "XDH";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final byte SEPARATOR = '+';
    private static final byte[] PROTOCOL_SALT = Bytes.concat(
            Longs.toByteArray(3195254534265565831L),
            Longs.toByteArray(8302438179253405948L),
            Longs.toByteArray(6794457759077931664L)
    );
    private static final char[] BASE32_HEX = "0123456789ABCDEFGHIJKLMNOPQRSTUV".toCharArray();

    private SessionKeyExchange26_4() {
    }

    public static KeyPair generateKeyPair(SecureRandom random) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KEY_ALGORITHM);
            generator.initialize(NamedParameterSpec.X25519, random);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("X25519 is not available on this JVM", e);
        }
    }

    public static PublicKey parsePublicKey(byte[] encoded) throws GeneralSecurityException {
        PublicKey key = KeyFactory.getInstance(KEY_ALGORITHM)
                .generatePublic(new X509EncodedKeySpec(encoded));
        if (!(key.getParams() instanceof NamedParameterSpec spec)
                || !NamedParameterSpec.X25519.getName().equals(spec.getName())) {
            throw new GeneralSecurityException("Expected X25519 public key parameters");
        }
        return key;
    }

    public static SessionKeys deriveServerSide(
            KeyPair serverKeyPair,
            String serverName,
            PublicKey clientPublicKey,
            String clientName,
            int protocolVersion,
            long salt,
            boolean authenticate
    ) throws GeneralSecurityException {
        return derive(
                serverKeyPair,
                serverKeyPair.getPublic(),
                clientPublicKey,
                serverName,
                clientName,
                protocolVersion,
                salt,
                authenticate
        );
    }

    public static SessionKeys deriveClientSide(
            KeyPair clientKeyPair,
            String serverName,
            PublicKey serverPublicKey,
            String clientName,
            int protocolVersion,
            long salt,
            boolean authenticate
    ) throws GeneralSecurityException {
        return derive(
                clientKeyPair,
                serverPublicKey,
                clientKeyPair.getPublic(),
                serverName,
                clientName,
                protocolVersion,
                salt,
                authenticate
        );
    }

    private static SessionKeys derive(
            KeyPair localKeyPair,
            PublicKey serverPublicKey,
            PublicKey clientPublicKey,
            String serverName,
            String clientName,
            int protocolVersion,
            long salt,
            boolean authenticate
    ) throws GeneralSecurityException {
        PublicKey peerKey = localKeyPair.getPublic().equals(serverPublicKey) ? clientPublicKey : serverPublicKey;

        KeyAgreement agreement = KeyAgreement.getInstance(KEY_ALGORITHM);
        agreement.init(localKeyPair.getPrivate(), NamedParameterSpec.X25519);
        agreement.doPhase(peerKey, true);
        byte[] sharedSecret = agreement.generateSecret();

        String connectionParams = "a=" + serverName + ";b=" + clientName + ";protocol=" + protocolVersion;
        String authParams = "a=" + serverName + ";b=" + clientName;

        KDF kdf = KDF.getInstance("HKDF-SHA256");
        HKDFParameterSpec.Builder extract = HKDFParameterSpec.ofExtract()
                .addIKM(sharedSecret)
                .addSalt(Longs.toByteArray(salt))
                .addSalt(PROTOCOL_SALT);

        SecretKey serverToClient = kdf.deriveKey("AES",
                extract.thenExpand(utf8("a_to_b;" + connectionParams), 16));
        SecretKey clientToServer = kdf.deriveKey("AES",
                extract.thenExpand(utf8("b_to_a;" + connectionParams), 16));
        SecretKey authKey = kdf.deriveKey(HMAC_ALGORITHM,
                extract.thenExpand(utf8("authenticate;" + authParams), 32));
        SecretKey integrityKey = kdf.deriveKey(HMAC_ALGORITHM,
                extract.thenExpand(utf8("verify;" + authParams), 32));

        byte[] serverPublicBytes = serverPublicKey.getEncoded();
        byte[] clientPublicBytes = clientPublicKey.getEncoded();

        Mac integrity = Mac.getInstance(HMAC_ALGORITHM);
        integrity.init(integrityKey);
        integrity.update(Ints.toByteArray(protocolVersion));
        integrity.update(SEPARATOR);
        integrity.update(Longs.toByteArray(salt));
        integrity.update(SEPARATOR);
        integrity.update((byte) (authenticate ? 1 : 2));
        integrity.update(SEPARATOR);
        integrity.update(utf8(serverName));
        integrity.update(SEPARATOR);
        integrity.update(serverPublicBytes);
        integrity.update(SEPARATOR);
        integrity.update(utf8(clientName));
        integrity.update(SEPARATOR);
        integrity.update(clientPublicBytes);
        byte[] integrityDigest = integrity.doFinal();

        Mac auth = Mac.getInstance(HMAC_ALGORITHM);
        auth.init(authKey);
        auth.update(serverPublicBytes);
        auth.update(SEPARATOR);
        auth.update(clientPublicBytes);
        String serverId = base32Hex(Arrays.copyOf(auth.doFinal(), 25));

        Random ivRandom = new Random(Arrays.hashCode(integrityDigest));
        byte[] serverToClientIv = new byte[16];
        byte[] clientToServerIv = new byte[16];
        ivRandom.nextBytes(serverToClientIv);
        ivRandom.nextBytes(clientToServerIv);

        return new SessionKeys(
                serverToClient,
                serverToClientIv,
                clientToServer,
                clientToServerIv,
                integrityDigest,
                serverId
        );
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    static String base32Hex(byte[] data) {
        StringBuilder out = new StringBuilder(data.length * 8 / 5);
        for (int i = 0; i + 5 <= data.length; i += 5) {
            long group = 0;
            for (int j = 0; j < 5; j++) {
                group = (group << 8) | (data[i + j] & 0xFF);
            }
            for (int shift = 35; shift >= 0; shift -= 5) {
                out.append(BASE32_HEX[(int) ((group >>> shift) & 0x1F)]);
            }
        }
        return out.toString();
    }

    public record SessionKeys(
            SecretKey serverToClient,
            byte[] serverToClientIv,
            SecretKey clientToServer,
            byte[] clientToServerIv,
            byte[] integrityDigest,
            String serverId
    ) {
    }
}
