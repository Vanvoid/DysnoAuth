/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.listener;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.database.User;

public record PreLoginResult(PreLoginState state, @Nullable Component message, User user) {
}
