/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import dev.dysnoauth.paper.protocol.ClientPublicKey;
import dev.dysnoauth.paper.protocol.SessionKeyExchange26_4;

import java.security.KeyPair;
import java.util.UUID;

public final class EncryptionData {

    public enum State {
        ENCRYPTION_REQUEST_SENT,
        APPLY_OPTIONS_SENT
    }

    private final String username;
    private final UUID uuid;
    private final ClientPublicKey publicKey;
    private final boolean modern26_4;
    private final KeyPair x25519KeyPair;
    private final long salt;
    private final byte[] legacyToken;
    private volatile State state;
    private volatile SessionKeyExchange26_4.SessionKeys sessionKeys;

    private EncryptionData(
            String username,
            UUID uuid,
            ClientPublicKey publicKey,
            boolean modern26_4,
            KeyPair x25519KeyPair,
            long salt,
            byte[] legacyToken
    ) {
        this.username = username;
        this.uuid = uuid;
        this.publicKey = publicKey;
        this.modern26_4 = modern26_4;
        this.x25519KeyPair = x25519KeyPair;
        this.salt = salt;
        this.legacyToken = legacyToken;
        this.state = State.ENCRYPTION_REQUEST_SENT;
    }

    public static EncryptionData legacyRsa(String username, byte[] token, ClientPublicKey publicKey, UUID uuid) {
        return new EncryptionData(username, uuid, publicKey, false, null, 0L, token);
    }

    public static EncryptionData modernX25519(String username, KeyPair x25519KeyPair, long salt, ClientPublicKey publicKey, UUID uuid) {
        return new EncryptionData(username, uuid, publicKey, true, x25519KeyPair, salt, null);
    }

    public String username() {
        return username;
    }

    public UUID uuid() {
        return uuid;
    }

    public ClientPublicKey publicKey() {
        return publicKey;
    }

    public boolean isModern26_4() {
        return modern26_4;
    }

    public KeyPair x25519KeyPair() {
        return x25519KeyPair;
    }

    public long salt() {
        return salt;
    }

    public byte[] legacyToken() {
        return legacyToken;
    }

    public State state() {
        return state;
    }

    public void markApplyOptionsSent(SessionKeyExchange26_4.SessionKeys keys) {
        this.sessionKeys = keys;
        this.state = State.APPLY_OPTIONS_SENT;
    }

    public SessionKeyExchange26_4.SessionKeys sessionKeys() {
        return sessionKeys;
    }
}
