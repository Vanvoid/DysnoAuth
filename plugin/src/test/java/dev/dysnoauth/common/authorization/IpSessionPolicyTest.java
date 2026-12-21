/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.authorization;

import dev.dysnoauth.common.authorization.IpSessionPolicy.Decision;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IpSessionPolicyTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    void sameIpUnderFiveDaysAllowsAutoLogin() {
        Instant fourDays23HoursLater = BASE_TIME.plus(Duration.ofDays(4)).plus(Duration.ofHours(23));

        Decision decision = IpSessionPolicy.evaluate(
                true, 5, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, fourDays23HoursLater
        );

        assertEquals(Decision.AUTO_LOGIN_IP_SESSION, decision);
        assertEquals(1L, IpSessionPolicy.daysRemaining(
                true, 5, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, fourDays23HoursLater
        ));
    }

    @Test
    void sameIpRightAfterLoginShowsFiveDaysRemaining() {
        Instant oneHourLater = BASE_TIME.plus(Duration.ofHours(1));

        Decision decision = IpSessionPolicy.evaluate(
                true, 5, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, oneHourLater
        );

        assertEquals(Decision.AUTO_LOGIN_IP_SESSION, decision);
        assertEquals(5L, IpSessionPolicy.daysRemaining(
                true, 5, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, oneHourLater
        ));
    }

    @Test
    void sameIpAtOrOverFiveDaysRequiresReverify() {
        Instant exactlyFiveDays = BASE_TIME.plus(Duration.ofDays(5));
        Instant sixDays = BASE_TIME.plus(Duration.ofDays(6));

        assertEquals(
                Decision.REQUIRE_LOGIN_REVERIFY_EXPIRED,
                IpSessionPolicy.evaluate(true, 5, false, true, "192.168.1.10", "192.168.1.10", BASE_TIME, exactlyFiveDays)
        );
        assertEquals(
                Decision.REQUIRE_LOGIN_REVERIFY_EXPIRED,
                IpSessionPolicy.evaluate(true, 5, false, true, "192.168.1.10", "192.168.1.10", BASE_TIME, sixDays)
        );
        assertEquals(0L, IpSessionPolicy.daysRemaining(
                true, 5, false, true, "192.168.1.10", "192.168.1.10", BASE_TIME, exactlyFiveDays
        ));
    }

    @Test
    void differentIpAlwaysRequiresLoginEvenWithinFiveDays() {
        Instant tenMinutesLater = BASE_TIME.plus(Duration.ofMinutes(10));

        Decision decision = IpSessionPolicy.evaluate(
                true, 5, false, true,
                "192.168.1.10", "10.0.0.5", BASE_TIME, tenMinutesLater
        );

        assertEquals(Decision.REQUIRE_LOGIN, decision);
        assertEquals(0L, IpSessionPolicy.daysRemaining(
                true, 5, false, true,
                "192.168.1.10", "10.0.0.5", BASE_TIME, tenMinutesLater
        ));
    }

    @Test
    void premiumAccountAlwaysAutoLoginsRegardlessOfIpOrAge() {
        Instant thirtyDaysLater = BASE_TIME.plus(Duration.ofDays(30));

        Decision decision = IpSessionPolicy.evaluate(
                true, 5, true, false,
                "192.168.1.10", "203.0.113.99", BASE_TIME, thirtyDaysLater
        );

        assertEquals(Decision.AUTO_LOGIN_PREMIUM, decision);
        assertEquals(-1L, IpSessionPolicy.daysRemaining(
                true, 5, true, false,
                "192.168.1.10", "203.0.113.99", BASE_TIME, thirtyDaysLater
        ));
    }

    @Test
    void zeroReverifyDaysNeverExpiresOnSameIp() {
        Instant oneYearLater = BASE_TIME.plus(Duration.ofDays(365));

        Decision decision = IpSessionPolicy.evaluate(
                true, 0, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, oneYearLater
        );

        assertEquals(Decision.AUTO_LOGIN_IP_SESSION, decision);
        assertEquals(-1L, IpSessionPolicy.daysRemaining(
                true, 0, false, true,
                "192.168.1.10", "192.168.1.10", BASE_TIME, oneYearLater
        ));
    }

    @Test
    void unregisteredAndDisabledIpSessionHandledCorrectly() {
        assertEquals(
                Decision.REQUIRE_REGISTER,
                IpSessionPolicy.evaluate(true, 5, false, false, "1.1.1.1", "1.1.1.1", BASE_TIME, BASE_TIME)
        );
        assertEquals(
                Decision.REQUIRE_LOGIN,
                IpSessionPolicy.evaluate(false, 5, false, true, "1.1.1.1", "1.1.1.1", BASE_TIME, BASE_TIME.plusSeconds(5))
        );
        assertEquals(
                Decision.REQUIRE_LOGIN,
                IpSessionPolicy.evaluate(true, 5, false, true, "1.1.1.1", "1.1.1.1", (Timestamp) null, BASE_TIME)
        );
    }
}
