/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.event.events;

import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.DysnoAuthAPI;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.event.events.PremiumLoginSwitchEvent;
import dev.dysnoauth.common.event.AuthenticPlayerBasedEvent;

public class AuthenticPremiumLoginSwitchEvent<P, S> extends AuthenticPlayerBasedEvent<P, S> implements PremiumLoginSwitchEvent<P, S> {
    public AuthenticPremiumLoginSwitchEvent(@Nullable User user, P player, DysnoAuthAPI<P, S> plugin) {
        super(user, player, plugin);
    }
}
