/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.common.command.commands;

import co.aikar.commands.annotation.*;
import net.kyori.adventure.audience.Audience;
import dev.dysnoauth.api.event.events.WrongPasswordEvent.AuthenticationSource;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.command.Command;
import dev.dysnoauth.common.command.InvalidCommandArgument;
import dev.dysnoauth.common.event.events.AuthenticPasswordChangeEvent;
import dev.dysnoauth.common.event.events.AuthenticWrongPasswordEvent;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.concurrent.CompletionStage;

@CommandAlias("changepassword|changepass|passwd|passch")
public class ChangePasswordCommand<P> extends Command<P> {
    public ChangePasswordCommand(AuthenticDysnoAuth<P, ?> plugin) {
        super(plugin);
    }

    @Default
    @Syntax("{@@syntax.change-password}")
    @CommandCompletion("%autocomplete.change-password")
    public CompletionStage<Void> onPasswordChange(Audience sender, P player, String oldPass, @Single String newPass) {
        return runAsync(() -> {
            var user = getUser(player);

            if (!user.isRegistered()) {
                throw new InvalidCommandArgument(getMessage("error-no-password"));
            }

            var hashed = user.getHashedPassword();
            var crypto = getCrypto(hashed);

            if (!crypto.matches(oldPass, hashed)) {
                plugin.getEventProvider()
                        .unsafeFire(plugin.getEventTypes().wrongPassword,
                                new AuthenticWrongPasswordEvent<>(user, player, plugin, AuthenticationSource.CHANGE_PASSWORD));
                throw new InvalidCommandArgument(getMessage("error-password-wrong"));
            }

            setPassword(sender, user, newPass, "info-editing");
            user.setLastPasswordAuth(Timestamp.from(Instant.now()));

            getDatabaseProvider().updateUser(user);
            plugin.onUserUpdated(user);

            sender.sendMessage(getMessage("info-edited"));

            plugin.getEventProvider().unsafeFire(plugin.getEventTypes().passwordChange, new AuthenticPasswordChangeEvent<>(user, player, plugin, hashed));
        });
    }

}
