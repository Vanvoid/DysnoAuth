/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.command.commands.staff;

import org.jetbrains.annotations.NotNull;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.command.Command;
import dev.dysnoauth.common.command.InvalidCommandArgument;

public class StaffCommand<P> extends Command<P> {
    public StaffCommand(AuthenticDysnoAuth<P, ?> plugin) {
        super(plugin);
    }

    @NotNull
    protected User getUserOtherWiseInform(String name) {
        var user = plugin.getDatabaseProvider().getByName(name);

        if (user == null) throw new InvalidCommandArgument(getMessage("error-unknown-user"));

        return user;
    }

    protected void requireOffline(User user) {
        if (plugin.isPresent(user.getUuid()))
            throw new InvalidCommandArgument(getMessage("error-player-online"));
    }

    protected P requireOnline(User user) {
        var player = plugin.getPlayerForUUID(user.getUuid());
        if (player == null)
            throw new InvalidCommandArgument(getMessage("error-player-offline"));
        return player;
    }

    protected P getPossiblyOnlinePlayer(User user) {
        return plugin.getPlayerForUUID(user.getUuid());
    }

    protected void requireUnAuthorized(P player) {
        if (plugin.getAuthorizationProvider().isAuthorized(player))
            throw new InvalidCommandArgument(getMessage("error-player-authorized"));
    }

    protected void requireRegistered(User user) {
        if (!user.isRegistered())
            throw new InvalidCommandArgument(getMessage("error-player-not-registered"));
    }

}
