/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.common.authorization.IpSessionPolicy;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.paper.PaperDysnoAuth;

import java.time.Instant;

/**
 * PlaceholderAPI expansion providing:
 * <ul>
 *     <li>%dysnoauth_authenticated%</li>
 *     <li>%dysnoauth_premium%</li>
 *     <li>%dysnoauth_2fa_enabled%</li>
 *     <li>%dysnoauth_session_days_left%</li>
 * </ul>
 */
public final class DysnoPlaceholderExpansion extends PlaceholderExpansion {

    private final PaperDysnoAuth plugin;

    public DysnoPlaceholderExpansion(PaperDysnoAuth plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "dysnoauth";
    }

    @Override
    public @NotNull String getAuthor() {
        return "DysnoAuth";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
        if (offlinePlayer == null) return "";

        Player player = offlinePlayer.getPlayer();
        User user = plugin.getCachedUser(offlinePlayer.getUniqueId());

        return switch (params.toLowerCase()) {
            case "authenticated" -> {
                boolean authed = player != null
                        && plugin.getAuthorizationProvider().isAuthorized(player)
                        && !plugin.getAuthorizationProvider().isAwaiting2FA(player);
                yield Boolean.toString(authed);
            }
            case "premium" -> Boolean.toString(user != null && user.autoLoginEnabled());
            case "2fa_enabled" -> Boolean.toString(user != null && user.getSecret() != null);
            case "session_days_left" -> {
                if (user == null) {
                    yield "0";
                }
                String currentIp = player != null
                        ? plugin.normalizeIpForComparison(user.getIp(), plugin.getPlatformHandle().getIP(player))
                        : user.getIp();
                long days = IpSessionPolicy.daysRemaining(
                        plugin.getConfiguration().get(ConfigurationKeys.IP_SESSION_ENABLED),
                        plugin.getConfiguration().get(ConfigurationKeys.IP_SESSION_REVERIFY_PASSWORD_DAYS),
                        user.autoLoginEnabled() || plugin.fromFloodgate(offlinePlayer.getUniqueId()),
                        user.isRegistered(),
                        user.getIp(),
                        currentIp,
                        user.getLastPasswordAuth() == null ? null : user.getLastPasswordAuth().toInstant(),
                        Instant.now()
                );
                yield days < 0 ? "unlimited" : Long.toString(days);
            }
            default -> null;
        };
    }
}
