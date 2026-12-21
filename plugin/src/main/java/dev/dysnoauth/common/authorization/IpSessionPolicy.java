/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.authorization;

import org.jetbrains.annotations.Nullable;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

/**
 * Evaluates Smart IP Session eligibility with periodic password re-verification.
 */
public final class IpSessionPolicy {

    public enum Decision {
        /**
         * Player has premium auto-login (or Floodgate/Bedrock); bypass password login completely.
         */
        AUTO_LOGIN_PREMIUM,
        /**
         * Player is not registered yet and must register.
         */
        REQUIRE_REGISTER,
        /**
         * Same IP as last login and within the configured re-verification window; auto-login via IP session.
         */
        AUTO_LOGIN_IP_SESSION,
        /**
         * Same IP as last login, but the periodic re-verification window (e.g. 5 days) has elapsed.
         */
        REQUIRE_LOGIN_REVERIFY_EXPIRED,
        /**
         * IP session disabled, IP changed, or no prior password authentication recorded.
         */
        REQUIRE_LOGIN
    }

    private IpSessionPolicy() {
    }

    public static Decision evaluate(
            boolean ipSessionEnabled,
            int reverifyPasswordDays,
            boolean autoLoginEnabled,
            boolean registered,
            @Nullable String savedIp,
            @Nullable String currentIp,
            @Nullable Instant lastPasswordAuth,
            Instant now
    ) {
        if (autoLoginEnabled) {
            return Decision.AUTO_LOGIN_PREMIUM;
        }
        if (!registered) {
            return Decision.REQUIRE_REGISTER;
        }
        if (!ipSessionEnabled || savedIp == null || currentIp == null || !savedIp.equals(currentIp) || lastPasswordAuth == null) {
            return Decision.REQUIRE_LOGIN;
        }
        if (reverifyPasswordDays <= 0) {
            return Decision.AUTO_LOGIN_IP_SESSION;
        }
        Instant expiry = lastPasswordAuth.plus(Duration.ofDays(reverifyPasswordDays));
        if (now.isBefore(expiry)) {
            return Decision.AUTO_LOGIN_IP_SESSION;
        }
        return Decision.REQUIRE_LOGIN_REVERIFY_EXPIRED;
    }

    public static Decision evaluate(
            boolean ipSessionEnabled,
            int reverifyPasswordDays,
            boolean autoLoginEnabled,
            boolean registered,
            @Nullable String savedIp,
            @Nullable String currentIp,
            @Nullable Timestamp lastPasswordAuth,
            Instant now
    ) {
        return evaluate(
                ipSessionEnabled,
                reverifyPasswordDays,
                autoLoginEnabled,
                registered,
                savedIp,
                currentIp,
                lastPasswordAuth == null ? null : lastPasswordAuth.toInstant(),
                now
        );
    }

    /**
     * Computes whole days remaining before periodic password re-verification is required.
     *
     * @return {@code -1} for unlimited (premium or {@code reverifyPasswordDays <= 0} while in valid IP session),
     * {@code 0} if no active IP session or expired, or {@code 1..reverifyPasswordDays} when active.
     */
    public static long daysRemaining(
            boolean ipSessionEnabled,
            int reverifyPasswordDays,
            boolean autoLoginEnabled,
            boolean registered,
            @Nullable String savedIp,
            @Nullable String currentIp,
            @Nullable Instant lastPasswordAuth,
            Instant now
    ) {
        Decision decision = evaluate(
                ipSessionEnabled,
                reverifyPasswordDays,
                autoLoginEnabled,
                registered,
                savedIp,
                currentIp,
                lastPasswordAuth,
                now
        );
        if (decision == Decision.AUTO_LOGIN_PREMIUM) {
            return -1L;
        }
        if (decision != Decision.AUTO_LOGIN_IP_SESSION) {
            return 0L;
        }
        if (reverifyPasswordDays <= 0 || lastPasswordAuth == null) {
            return -1L;
        }
        Instant expiry = lastPasswordAuth.plus(Duration.ofDays(reverifyPasswordDays));
        long millisLeft = Duration.between(now, expiry).toMillis();
        if (millisLeft <= 0) {
            return 0L;
        }
        return Math.max(1L, (long) Math.ceil(millisLeft / 86_400_000.0));
    }
}
