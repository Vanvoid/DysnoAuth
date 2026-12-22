/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.authorization;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import dev.dysnoauth.api.authorization.AuthorizationProvider;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.event.events.AuthenticatedEvent;
import dev.dysnoauth.api.totp.TOTPData;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.AuthenticHandler;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.event.events.AuthenticAuthenticatedEvent;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class AuthenticAuthorizationProvider<P, S> extends AuthenticHandler<P, S> implements AuthorizationProvider<P> {

    private final Map<P, Boolean> unAuthorized;
    private final Map<P, Boolean> reverifyExpired;
    private final Map<P, String> awaiting2FA;
    private final Cache<UUID, EmailVerifyData> emailConfirmCache;
    private final Cache<UUID, String> passwordResetCache;

    public AuthenticAuthorizationProvider(AuthenticDysnoAuth<P, S> plugin) {
        super(plugin);
        unAuthorized = new ConcurrentHashMap<>();
        reverifyExpired = new ConcurrentHashMap<>();
        awaiting2FA = new ConcurrentHashMap<>();

        var millis = plugin.getConfiguration().get(ConfigurationKeys.MILLISECONDS_TO_REFRESH_NOTIFICATION);

        if (millis > 0) {
            plugin.repeat(this::notifyUnauthorized, 0, millis);
        }

        plugin.repeat(this::broadcastActionbars, 0, 1000);

        emailConfirmCache = Caffeine.newBuilder()
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();

        passwordResetCache = Caffeine.newBuilder()
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();
    }

    public Cache<UUID, EmailVerifyData> getEmailConfirmCache() {
        return emailConfirmCache;
    }

    public Cache<UUID, String> getPasswordResetCache() {
        return passwordResetCache;
    }

    public void onExit(P player) {
        stopTracking(player);
        awaiting2FA.remove(player);
        emailConfirmCache.invalidate(platformHandle.getUUIDForPlayer(player));
        passwordResetCache.invalidate(platformHandle.getUUIDForPlayer(player));
    }

    @Override
    public boolean isAuthorized(P player) {
        return !unAuthorized.containsKey(player);
    }

    @Override
    public boolean isAwaiting2FA(P player) {
        return awaiting2FA.containsKey(player);
    }

    public boolean isReverifyExpired(P player) {
        return Boolean.TRUE.equals(reverifyExpired.get(player));
    }

    @Override
    public void authorize(User user, P player, AuthenticatedEvent.AuthenticationReason reason) {
        if (isAuthorized(player)) {
            throw new IllegalStateException("Player is already authorized");
        }
        stopTracking(player);

        var now = Timestamp.from(Instant.now());
        user.setLastAuthentication(now);
        user.setIp(plugin.formatIpForStorage(platformHandle.getIP(player)));
        if (reason == AuthenticatedEvent.AuthenticationReason.LOGIN
                || reason == AuthenticatedEvent.AuthenticationReason.REGISTER) {
            user.setLastPasswordAuth(now);
        }
        plugin.getDatabaseProvider().updateUser(user);
        plugin.onUserUpdated(user);

        var audience = platformHandle.getAudienceForPlayer(player);

        audience.clearTitle();
        audience.sendActionBar(Component.empty());
        plugin.getEventProvider().fire(plugin.getEventTypes().authenticated, new AuthenticAuthenticatedEvent<>(user, player, plugin, reason));
        plugin.authorize(player, user, audience);
    }

    @Override
    public boolean confirmTwoFactorAuth(P player, Integer code, User user) {
        var secret = awaiting2FA.get(player);
        if (plugin.getTOTPProvider().verify(code, secret)) {
            user.setSecret(secret);
            plugin.getDatabaseProvider().updateUser(user);
            plugin.onUserUpdated(user);
            return true;
        }
        return false;
    }

    public void startTracking(User user, P player) {
        startTracking(user, player, false);
    }

    public void startTracking(User user, P player, boolean reverifySessionExpired) {
        var audience = platformHandle.getAudienceForPlayer(player);

        unAuthorized.put(player, user.isRegistered());
        if (reverifySessionExpired) {
            reverifyExpired.put(player, true);
        } else {
            reverifyExpired.remove(player);
        }

        plugin.cancelOnExit(plugin.delay(() -> {
            if (!unAuthorized.containsKey(player)) return;
            sendInfoMessage(player, user.isRegistered(), isReverifyExpired(player), audience);
        }, 250), player);

        var limit = plugin.getConfiguration().get(ConfigurationKeys.SECONDS_TO_AUTHORIZE);

        if (limit > 0) {
            plugin.cancelOnExit(plugin.delay(() -> {
                if (!unAuthorized.containsKey(player)) return;
                platformHandle.kick(player, plugin.getMessages().getMessage("kick-time-limit"));
            }, limit * 1000L), player);
        }
    }

    public void sendPromptNow(P player) {
        Boolean registered = unAuthorized.get(player);
        if (registered == null) return;
        var audience = platformHandle.getAudienceForPlayer(player);
        if (audience == null) return;
        sendInfoMessage(player, registered, isReverifyExpired(player), audience);
    }

    private void broadcastActionbars() {
        var wrong = new HashSet<P>();
        unAuthorized.forEach((player, registered) -> {
            var audience = platformHandle.getAudienceForPlayer(player);

            if (audience == null) {
                wrong.add(player);
                return;
            }
            if (plugin.shouldSuppressAuthPrompt(player)) {
                return;
            }

            sendActionBar(registered, audience);
        });

        wrong.forEach(player -> {
            unAuthorized.remove(player);
            reverifyExpired.remove(player);
        });
    }

    private void sendActionBar(boolean registered, Audience audience) {
        if (plugin.getConfiguration().get(ConfigurationKeys.USE_ACTION_BAR)) {
            audience.sendActionBar(plugin.getMessages().getMessage(registered ? "action-bar-login" : "action-bar-register"));
        }
    }

    private void sendInfoMessage(P player, boolean registered, boolean reverifySessionExpired, Audience audience) {
        if (plugin.shouldSuppressAuthPrompt(player)) return;

        if (registered && reverifySessionExpired) {
            int days = plugin.getConfiguration().get(ConfigurationKeys.IP_SESSION_REVERIFY_PASSWORD_DAYS);
            audience.sendMessage(plugin.getMessages().getMessage("prompt-session-reverify-expired",
                    "%days%", String.valueOf(days)));
        } else {
            audience.sendMessage(plugin.getMessages().getMessage(registered ? "prompt-login" : "prompt-register"));
        }
        if (!plugin.getConfiguration().get(ConfigurationKeys.USE_TITLES) || plugin.shouldSuppressAuthTitle(player)) return;
        var toRefresh = plugin.getConfiguration().get(ConfigurationKeys.MILLISECONDS_TO_REFRESH_NOTIFICATION);
        audience.showTitle(Title.title(
                plugin.getMessages().getMessage(registered ? "title-login" : "title-register"),
                plugin.getMessages().getMessage(registered ? "sub-title-login" : "sub-title-register"),
                Title.Times.times(
                        Duration.ofMillis(0),
                        Duration.ofMillis(toRefresh > 0 ?
                                (long) (toRefresh * 1.1) :
                                10000
                        ),
                        Duration.ofMillis(0)
                )
        ));
    }

    public void stopTracking(P player) {
        unAuthorized.remove(player);
        reverifyExpired.remove(player);
    }

    public void notifyUnauthorized() {
        var wrong = new HashSet<P>();
        unAuthorized.forEach((player, registered) -> {
            var audience = platformHandle.getAudienceForPlayer(player);

            if (audience == null) {
                wrong.add(player);
                return;
            }

            sendInfoMessage(player, registered, isReverifyExpired(player), audience);
        });

        wrong.forEach(player -> {
            unAuthorized.remove(player);
            reverifyExpired.remove(player);
        });
    }

    public record EmailVerifyData(String email, String token, UUID uuid) {
    }

    public void beginTwoFactorAuth(User user, P player, TOTPData data) {
        awaiting2FA.put(player, data.secret());

        var limbo = plugin.getServerHandler().chooseLimboServer(user, player);

        if (limbo == null) {
            platformHandle.kick(player, plugin.getMessages().getMessage("kick-no-limbo"));
            return;
        }

        platformHandle.movePlayer(player, limbo).whenComplete((t, e) -> {
            if (t != null || e != null) awaiting2FA.remove(player);
        });
    }
}
