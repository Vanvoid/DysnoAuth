/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import io.netty.channel.Channel;
import org.bukkit.Bukkit;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.paper.PaperDysnoAuth;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Prevents ghost players and duplicate concurrent login/handshake sessions for the same account.
 */
public final class AntiGhostGuard {

    private final PaperDysnoAuth plugin;
    private final ConcurrentMap<String, Channel> activeHandshakes = new ConcurrentHashMap<>();

    public AntiGhostGuard(PaperDysnoAuth plugin) {
        this.plugin = plugin;
    }

    public boolean tryAcquireHandshake(String username, Channel channel) {
        if (Bukkit.getPlayerExact(username) != null) {
            return false;
        }
        if (!plugin.getConfiguration().get(ConfigurationKeys.ANTI_GHOST_PLAYER_ENABLED)) {
            return true;
        }

        String key = username.toLowerCase(Locale.ROOT);
        AtomicBoolean acquired = new AtomicBoolean(false);
        activeHandshakes.compute(key, (k, existing) -> {
            if (existing != null && existing != channel && existing.isActive()) {
                return existing;
            }
            acquired.set(true);
            return channel;
        });

        if (acquired.get()) {
            channel.closeFuture().addListener(future -> activeHandshakes.remove(key, channel));
        }
        return acquired.get();
    }

    public void releaseHandshake(String username, Channel channel) {
        if (username == null || channel == null) return;
        activeHandshakes.remove(username.toLowerCase(Locale.ROOT), channel);
    }

    public void clear() {
        activeHandshakes.clear();
    }
}
