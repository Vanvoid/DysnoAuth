/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.login.client.WrapperLoginClientEncryptionResponse;
import com.github.retrooper.packetevents.wrapper.login.client.WrapperLoginClientLoginStart;
import com.github.retrooper.packetevents.wrapper.login.server.WrapperLoginServerApplyOptions;
import com.github.retrooper.packetevents.wrapper.login.server.WrapperLoginServerDisconnect;
import com.github.retrooper.packetevents.wrapper.login.server.WrapperLoginServerEncryptionRequest;
import io.netty.channel.Channel;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.config.MessageKeys;
import dev.dysnoauth.common.listener.AuthenticListeners;
import dev.dysnoauth.common.util.GeneralUtil;
import dev.dysnoauth.paper.protocol.CipherHandlers;
import dev.dysnoauth.paper.protocol.ClientPublicKey;
import dev.dysnoauth.paper.protocol.EncryptionUtil;
import dev.dysnoauth.paper.protocol.SessionKeyExchange26_4;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

import static dev.dysnoauth.paper.protocol.ProtocolUtil.getServerVersion;

public class PaperListeners extends AuthenticListeners<PaperDysnoAuth, Player, World> implements Listener {

    private static final String KEY_EXCHANGE_SERVER_ID = "server";

    private final KeyPair rsaKeyPair = EncryptionUtil.generateKeyPair();
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentMap<Channel, EncryptionData> pendingLogins = new ConcurrentHashMap<>();
    private final FloodgateHelper floodgateHelper;
    private final Cache<UUID, String> ipCache;
    private final Cache<UUID, User> readOnlyUserCache;
    private final Cache<UUID, Location> spawnLocationCache;

    public PaperListeners(PaperDysnoAuth plugin) {
        super(plugin);

        floodgateHelper = this.plugin.floodgateEnabled() ? new FloodgateHelper() : null;

        ipCache = Caffeine.newBuilder()
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .build();

        readOnlyUserCache = Caffeine.newBuilder()
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .build();

        spawnLocationCache = Caffeine.newBuilder()
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .build();
    }

    public Cache<UUID, Location> getSpawnLocationCache() {
        return spawnLocationCache;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.evictCachedUser(player.getUniqueId());
        GeneralUtil.runAsync(() -> onPlayerDisconnect(player));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.getHealth() == 0) {
            var maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
            double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
            player.setHealth(maxHealth);
        }
        var data = readOnlyUserCache.getIfPresent(player.getUniqueId());
        if (data == null && !plugin.fromFloodgate(player.getName()) && !plugin.fromFloodgate(player.getUniqueId())) {
            player.kick(Component.text("Internal error, please try again later."));
            return;
        }
        readOnlyUserCache.invalidate(player.getUniqueId());
        onPostLogin(player, data);

        if (!plugin.getAuthorizationProvider().isAuthorized(player)) {
            User finalData = data;
            plugin.promptPlayerLoginOrCaptcha(player, finalData);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (plugin.fromFloodgate(event.getName())) {
            if (event.getAddress() != null) {
                ipCache.put(event.getUniqueId(), event.getAddress().getHostAddress());
            }
            return;
        }

        var user = plugin.getDatabaseProvider().getByName(event.getName());
        if (user == null) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Component.text("Internal error, please try again later."));
            return;
        }

        var newProfile = Bukkit.createProfileExact(user.getUuid(), event.getName());
        event.setPlayerProfile(newProfile);
        if (event.getAddress() != null) {
            ipCache.put(user.getUuid(), event.getAddress().getHostAddress());
        }
        readOnlyUserCache.put(user.getUuid(), user);
        plugin.onUserUpdated(user);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void chooseWorld(AsyncPlayerSpawnLocationEvent event) {
        var connection = event.getConnection();
        UUID uuid = connection.getProfile().getId();
        if (uuid == null) {
            connection.disconnect(Component.text("Internal error, please try again later."));
            return;
        }

        String ip = null;
        var clientAddress = connection.getClientAddress();
        if (clientAddress != null && clientAddress.getAddress() != null) {
            ip = clientAddress.getAddress().getHostAddress();
        }
        if (ip == null) {
            ip = ipCache.getIfPresent(uuid);
        }
        ipCache.invalidate(uuid);

        if (ip == null) {
            connection.disconnect(Component.text("Internal error, please try again later."));
            return;
        }

        var world = chooseServerByUUID(uuid, ip, readOnlyUserCache.getIfPresent(uuid));
        spawnLocationCache.invalidate(uuid);
        if (world.value() == null) {
            connection.disconnect(plugin.getMessages().getMessage("kick-no-" + (world.key() ? "lobby" : "limbo")));
            return;
        }

        Location currentSpawn = event.getSpawnLocation();
        if (!event.isNewPlayer()
                && currentSpawn != null
                && currentSpawn.getWorld() != null
                && !plugin.getConfiguration().get(ConfigurationKeys.LIMBO).contains(currentSpawn.getWorld().getName())) {
            if (plugin.getConfiguration().get(ConfigurationKeys.LIMBO).contains(world.value().getName())) {
                spawnLocationCache.put(uuid, currentSpawn);
            } else {
                return;
            }
        }

        event.setSpawnLocation(world.value().getSpawnLocation());
    }

    public void onPacketReceive(PacketReceiveEvent event) {
        event.setCancelled(true);

        if (event.getPacketType() == PacketType.Login.Client.OPTIONS_APPLIED) {
            handleOptionsApplied((Channel) event.getChannel(), event.getUser());
            return;
        }

        var copy = event.clone();
        AuthenticDysnoAuth.EXECUTOR.execute(() -> {
            try {
                asyncPacketReceive(copy);
            } finally {
                copy.cleanUp();
            }
        });
    }

    private void handleOptionsApplied(Channel channel, com.github.retrooper.packetevents.protocol.player.User user) {
        EncryptionData data = pendingLogins.remove(channel);
        if (data == null || data.state() != EncryptionData.State.APPLY_OPTIONS_SENT || data.sessionKeys() == null) {
            kickPlayer("Illegal options state", user);
            return;
        }

        var keys = data.sessionKeys();
        try {
            CipherHandlers.enableEncryption(
                    channel,
                    keys.clientToServer(),
                    keys.clientToServerIv(),
                    keys.serverToClient(),
                    keys.serverToClientIv()
            );
        } catch (GeneralSecurityException e) {
            plugin.getLogger().error("Failed to enable 26.4+ encryption for " + data.username(), e);
            kickPlayer("Couldn't enable encryption", user);
            return;
        }

        receiveFakeStartPacket(data.username(), data.publicKey(), channel, data.uuid(), user);
    }

    private void asyncPacketReceive(PacketReceiveEvent event) {
        var user = event.getUser();
        var type = event.getPacketType();
        var channel = (Channel) event.getChannel();

        plugin.getLogger().debug("Packet received " + type + " from " + user.getName() + " (" + user.getAddress() + ")");

        if (type == PacketType.Login.Client.LOGIN_START) {
            handleLoginStart(event, user, channel);
        } else if (type == PacketType.Login.Client.ENCRYPTION_RESPONSE) {
            handleEncryptionResponse(event, user, channel);
        }
    }

    private void handleLoginStart(PacketReceiveEvent event, com.github.retrooper.packetevents.protocol.player.User user, Channel channel) {
        var packet = new WrapperLoginClientLoginStart(event);
        pendingLogins.remove(channel);

        if (plugin.floodgateEnabled() && floodgateHelper != null) {
            if (!floodgateHelper.processFloodgateTasks(event, packet)) {
                return;
            }
        }

        var username = packet.getUsername();

        Optional<ClientPublicKey> clientKey;
        if (getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_19_3)) {
            clientKey = Optional.empty();
        } else {
            clientKey = packet.getSignatureData().map(data -> new ClientPublicKey(
                    data.getTimestamp(),
                    data.getPublicKey(),
                    data.getSignature()
            ));
        }

        if (!plugin.getAntiGhostGuard().tryAcquireHandshake(username, channel)) {
            kickPlayer(plugin.getMessages().getMessage(MessageKeys.KICK_ALREADY_CONNECTED.key()), user);
            return;
        }

        if (plugin.fromFloodgate(username)) {
            receiveFakeStartPacket(username, clientKey.orElse(null), channel, UUID.randomUUID(), user);
            return;
        }

        var preLoginResult = onPreLogin(username, user.getAddress().getAddress());
        switch (preLoginResult.state()) {
            case DENIED -> {
                plugin.getAntiGhostGuard().releaseHandshake(username, channel);
                assert preLoginResult.message() != null;
                kickPlayer(preLoginResult.message(), user);
            }
            case FORCE_ONLINE -> {
                try {
                    boolean modern26_4 = user.getClientVersion().isNewerThanOrEquals(ClientVersion.V_26_4);
                    if (modern26_4) {
                        KeyPair x25519Pair = SessionKeyExchange26_4.generateKeyPair(random);
                        long salt = random.nextLong();
                        EncryptionData data = EncryptionData.modernX25519(
                                username,
                                x25519Pair,
                                salt,
                                clientKey.orElse(null),
                                preLoginResult.user().getUuid()
                        );
                        registerPendingLogin(channel, data);

                        var request = new WrapperLoginServerEncryptionRequest(
                                salt,
                                KEY_EXCHANGE_SERVER_ID,
                                x25519Pair.getPublic(),
                                true
                        );
                        PacketEvents.getAPI().getProtocolManager().sendPacket(channel, request);
                    } else {
                        byte[] token = EncryptionUtil.generateVerifyToken(random);
                        EncryptionData data = EncryptionData.legacyRsa(
                                username,
                                token,
                                clientKey.orElse(null),
                                preLoginResult.user().getUuid()
                        );
                        registerPendingLogin(channel, data);

                        var request = new WrapperLoginServerEncryptionRequest(
                                "",
                                rsaKeyPair.getPublic(),
                                token,
                                true
                        );
                        PacketEvents.getAPI().getProtocolManager().sendPacket(channel, request);
                    }
                } catch (Exception e) {
                    pendingLogins.remove(channel);
                    plugin.getAntiGhostGuard().releaseHandshake(username, channel);
                    plugin.getLogger().error("Failed to send encryption request for player " + username + "! Kicking player.", e);
                    kickPlayer("Internal error", user);
                }
            }
            default -> receiveFakeStartPacket(username, clientKey.orElse(null), channel, UUID.randomUUID(), user);
        }
    }

    private void registerPendingLogin(Channel channel, EncryptionData data) {
        pendingLogins.put(channel, data);
        channel.closeFuture().addListener(f -> pendingLogins.remove(channel, data));
    }

    private void handleEncryptionResponse(PacketReceiveEvent event, com.github.retrooper.packetevents.protocol.player.User user, Channel channel) {
        EncryptionData data = pendingLogins.get(channel);
        if (data == null || data.state() != EncryptionData.State.ENCRYPTION_REQUEST_SENT) {
            kickPlayer("Illegal encryption state", user);
            return;
        }

        var packet = new WrapperLoginClientEncryptionResponse(event);
        if (data.isModern26_4()) {
            handleModernEncryptionResponse(packet, data, user, channel);
        } else {
            handleLegacyEncryptionResponse(packet, data, user, channel);
        }
    }

    private void handleModernEncryptionResponse(
            WrapperLoginClientEncryptionResponse packet,
            EncryptionData data,
            com.github.retrooper.packetevents.protocol.player.User user,
            Channel channel
    ) {
        SessionKeyExchange26_4.SessionKeys keys;
        try {
            PublicKey clientKey = SessionKeyExchange26_4.parsePublicKey(packet.getClientKeyBytes());
            keys = SessionKeyExchange26_4.deriveServerSide(
                    data.x25519KeyPair(),
                    KEY_EXCHANGE_SERVER_ID,
                    clientKey,
                    data.username(),
                    user.getClientVersion().getProtocolVersion(),
                    data.salt(),
                    true
            );
            if (!MessageDigest.isEqual(keys.integrityDigest(), packet.getSignature())) {
                pendingLogins.remove(channel);
                kickPlayer("Invalid encryption signature", user);
                return;
            }
        } catch (GeneralSecurityException e) {
            pendingLogins.remove(channel);
            kickPlayer("Invalid encryption payload", user);
            return;
        }

        try {
            if (!hasJoined(data.username(), keys.serverId(), user.getAddress().getAddress())) {
                pendingLogins.remove(channel);
                kickPlayer("Invalid session", user);
                return;
            }
        } catch (IOException e) {
            pendingLogins.remove(channel);
            if (e instanceof SocketTimeoutException) {
                plugin.getLogger().warn("Session verification timed out (5 seconds) for " + data.username());
            }
            kickPlayer("Cannot verify session", user);
            return;
        }

        // Ask client to enable encryption (26.4+); client replies with OPTIONS_APPLIED in plaintext.
        data.markApplyOptionsSent(keys);
        PacketEvents.getAPI().getProtocolManager().sendPacket(
                channel,
                new WrapperLoginServerApplyOptions(WrapperLoginServerApplyOptions.FLAG_ENCRYPTION)
        );
    }

    private void handleLegacyEncryptionResponse(
            WrapperLoginClientEncryptionResponse packet,
            EncryptionData data,
            com.github.retrooper.packetevents.protocol.player.User user,
            Channel channel
    ) {
        pendingLogins.remove(channel);

        if (!verifyNonce(packet, data.publicKey(), data.legacyToken().clone())) {
            kickPlayer("Invalid nonce", user);
            return;
        }

        SecretKey loginKey;
        try {
            loginKey = EncryptionUtil.decryptSharedKey(rsaKeyPair.getPrivate(), packet.getEncryptedSharedSecret());
        } catch (GeneralSecurityException securityEx) {
            kickPlayer("Cannot decrypt shared secret", user);
            return;
        }

        try {
            channel.eventLoop().submit(() -> {
                byte[] secretBytes = loginKey.getEncoded();
                CipherHandlers.enableEncryption(channel, loginKey, secretBytes, loginKey, secretBytes);
                return null;
            }).get();
        } catch (Exception e) {
            kickPlayer("Couldn't enable encryption", user);
            return;
        }

        var serverId = EncryptionUtil.getServerIdHashString("", loginKey, rsaKeyPair.getPublic());
        try {
            if (hasJoined(data.username(), serverId, user.getAddress().getAddress())) {
                receiveFakeStartPacket(data.username(), data.publicKey(), channel, data.uuid(), user);
            } else {
                kickPlayer("Invalid session", user);
            }
        } catch (IOException e) {
            if (e instanceof SocketTimeoutException) {
                plugin.getLogger().warn("Session verification timed out (5 seconds) for " + data.username());
            }
            kickPlayer("Cannot verify session", user);
        }
    }

    private void receiveFakeStartPacket(
            String username,
            ClientPublicKey clientKey,
            Channel channel,
            UUID uuid,
            com.github.retrooper.packetevents.protocol.player.User user
    ) {
        ClientVersion clientVersion = user.getClientVersion() != null
                ? user.getClientVersion()
                : getServerVersion().toClientVersion();
        WrapperLoginClientLoginStart startPacket;
        if (clientVersion.isNewerThanOrEquals(ClientVersion.V_1_20)) {
            startPacket = new WrapperLoginClientLoginStart(clientVersion, username, clientKey == null ? null : clientKey.toSignatureData(), uuid);
        } else if (clientVersion.isNewerThanOrEquals(ClientVersion.V_1_19)) {
            startPacket = new WrapperLoginClientLoginStart(clientVersion, username, clientKey == null ? null : clientKey.toSignatureData());
        } else {
            startPacket = new WrapperLoginClientLoginStart(clientVersion, username);
        }
        PacketEvents.getAPI().getProtocolManager().receivePacketSilently(channel, startPacket);
    }

    public boolean hasJoined(String username, String serverHash, InetAddress hostIp) throws IOException {
        String url;
        if (hostIp instanceof Inet6Address || plugin.getConfiguration().get(ConfigurationKeys.ALLOW_PROXY_CONNECTIONS)) {
            url = String.format("https://sessionserver.mojang.com/session/minecraft/hasJoined?username=%s&serverId=%s", username, serverHash);
        } else {
            var encodedIP = URLEncoder.encode(hostIp.getHostAddress(), StandardCharsets.UTF_8);
            url = String.format("https://sessionserver.mojang.com/session/minecraft/hasJoined?username=%s&serverId=%s&ip=%s", username, serverHash, encodedIP);
        }

        var conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        conn.connect();
        int responseCode = conn.getResponseCode();
        conn.disconnect();
        return responseCode == 200;
    }

    private void kickPlayer(String reason, com.github.retrooper.packetevents.protocol.player.User player) {
        kickPlayer(Component.text(reason), player);
    }

    private void kickPlayer(Component reason, com.github.retrooper.packetevents.protocol.player.User player) {
        var kickPacket = new WrapperLoginServerDisconnect(reason);
        try {
            PacketEvents.getAPI().getProtocolManager().sendPacket(player.getChannel(), kickPacket);
        } finally {
            player.closeConnection();
        }
    }

    private boolean verifyNonce(
            WrapperLoginClientEncryptionResponse packet,
            ClientPublicKey clientPublicKey,
            byte[] expectedToken
    ) {
        try {
            if (getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_19)
                    && !getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_19_3)) {
                if (clientPublicKey == null) {
                    return EncryptionUtil.verifyNonce(expectedToken, rsaKeyPair.getPrivate(), packet.getEncryptedVerifyToken().get());
                } else {
                    PublicKey publicKey = clientPublicKey.key();
                    var optSignature = packet.getSaltSignature();
                    if (optSignature.isEmpty()) {
                        return false;
                    }
                    var signature = optSignature.get();
                    return EncryptionUtil.verifySignedNonce(expectedToken, publicKey, signature.getSalt(), signature.getSignature());
                }
            } else {
                return EncryptionUtil.verifyNonce(expectedToken, rsaKeyPair.getPrivate(), packet.getEncryptedVerifyToken().get());
            }
        } catch (Exception e) {
            return false;
        }
    }
}
