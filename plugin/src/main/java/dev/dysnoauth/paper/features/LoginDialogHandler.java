/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.dialog.CommonDialogData;
import com.github.retrooper.packetevents.protocol.dialog.ConfirmationDialog;
import com.github.retrooper.packetevents.protocol.dialog.Dialog;
import com.github.retrooper.packetevents.protocol.dialog.DialogAction;
import com.github.retrooper.packetevents.protocol.dialog.action.DynamicCustomAction;
import com.github.retrooper.packetevents.protocol.dialog.body.DialogBody;
import com.github.retrooper.packetevents.protocol.dialog.body.PlainMessage;
import com.github.retrooper.packetevents.protocol.dialog.body.PlainMessageDialogBody;
import com.github.retrooper.packetevents.protocol.dialog.button.ActionButton;
import com.github.retrooper.packetevents.protocol.dialog.button.CommonButtonData;
import com.github.retrooper.packetevents.protocol.dialog.input.Input;
import com.github.retrooper.packetevents.protocol.dialog.input.TextInputControl;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.wrapper.common.server.WrapperCommonServerShowDialog;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCustomClickAction;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.event.events.AuthenticatedEvent;
import dev.dysnoauth.api.event.events.WrongPasswordEvent.AuthenticationSource;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.event.events.AuthenticWrongPasswordEvent;
import dev.dysnoauth.paper.PaperDysnoAuth;

import java.util.ArrayList;
import java.util.List;

/**
 * Native Minecraft 1.21.6+ / 26.x Dialog UI for Login & Register via PacketEvents.
 */
public final class LoginDialogHandler extends PacketListenerAbstract {

    private static final String NAMESPACE = "dysnoauth";
    private static final String ACTION_SUBMIT = "submit";
    private static final String ACTION_DISCONNECT = "disconnect";
    private static final String FIELD_PASSWORD = "psw1";
    private static final String FIELD_CONFIRM = "psw2";
    private static final String FIELD_TOTP = "totp";

    private final PaperDysnoAuth plugin;

    public LoginDialogHandler(PaperDysnoAuth plugin) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
    }

    public boolean canUseDialogs(Player player) {
        if (player == null || !plugin.getConfiguration().get(ConfigurationKeys.DIALOGS_ENABLED)) {
            return false;
        }
        if (plugin.fromFloodgate(player.getUniqueId())) {
            return false;
        }
        var peUser = PacketEvents.getAPI().getPlayerManager().getUser(player);
        return peUser != null && peUser.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_6);
    }

    public void sendAuthDialog(Player player, User user, boolean reverifyExpired, @Nullable Component errorFeedback) {
        if (!canUseDialogs(player) || !player.isOnline() || plugin.getAuthorizationProvider().isAuthorized(player)) {
            return;
        }

        boolean registered = user.isRegistered();
        List<DialogBody> bodies = new ArrayList<>();
        if (errorFeedback != null) {
            bodies.add(new PlainMessageDialogBody(new PlainMessage(errorFeedback, 240)));
        } else if (registered && reverifyExpired) {
            int days = plugin.getConfiguration().get(ConfigurationKeys.IP_SESSION_REVERIFY_PASSWORD_DAYS);
            bodies.add(new PlainMessageDialogBody(new PlainMessage(
                    plugin.getMessages().getMessage("dialog.body-reverify", "%days%", String.valueOf(days)),
                    240
            )));
        } else {
            bodies.add(new PlainMessageDialogBody(new PlainMessage(
                    plugin.getMessages().getMessage(registered ? "dialog.body-login" : "dialog.body-register"),
                    240
            )));
        }

        List<Input> inputs = new ArrayList<>();
        inputs.add(new Input(
                FIELD_PASSWORD,
                new TextInputControl(
                        200,
                        plugin.getMessages().getMessage("dialog.label-password"),
                        true,
                        "",
                        200,
                        null
                )
        ));

        if (!registered) {
            inputs.add(new Input(
                    FIELD_CONFIRM,
                    new TextInputControl(
                            200,
                            plugin.getMessages().getMessage("dialog.label-confirm-password"),
                            true,
                            "",
                            200,
                            null
                    )
            ));
        } else if (user.getSecret() != null && plugin.getTOTPProvider() != null) {
            inputs.add(new Input(
                    FIELD_TOTP,
                    new TextInputControl(
                            200,
                            plugin.getMessages().getMessage("dialog.label-totp"),
                            true,
                            "",
                            16,
                            null
                    )
            ));
        }

        CommonDialogData data = new CommonDialogData(
                plugin.getMessages().getMessage(registered ? "dialog.title-login" : "dialog.title-register"),
                null,
                true,
                false,
                DialogAction.CLOSE,
                bodies,
                inputs
        );

        ActionButton submitBtn = new ActionButton(
                new CommonButtonData(plugin.getMessages().getMessage("dialog.button-submit"), null, 150),
                new DynamicCustomAction(new ResourceLocation(NAMESPACE, ACTION_SUBMIT), null)
        );
        ActionButton disconnectBtn = new ActionButton(
                new CommonButtonData(plugin.getMessages().getMessage("dialog.button-disconnect"), null, 150),
                new DynamicCustomAction(new ResourceLocation(NAMESPACE, ACTION_DISCONNECT), null)
        );

        Dialog dialog = new ConfirmationDialog(data, submitBtn, disconnectBtn);
        player.clearTitle();
        PacketEvents.getAPI().getPlayerManager().sendPacket(
                player,
                new WrapperCommonServerShowDialog<>(PacketType.Play.Server.SHOW_DIALOG, dialog)
        );
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled()) return;
        if (event.getPacketType() != PacketType.Play.Client.CUSTOM_CLICK_ACTION) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        var packet = new WrapperPlayClientCustomClickAction(event);
        ResourceLocation id = packet.getId();
        if (!NAMESPACE.equals(id.getNamespace())) return;

        event.setCancelled(true);
        if (plugin.getAuthorizationProvider().isAuthorized(player)) return;

        String action = id.getKey();
        if (ACTION_DISCONNECT.equals(action)) {
            Bukkit.getScheduler().runTask(plugin.getBootstrap(), () -> {
                if (player.isOnline()) {
                    player.kick(plugin.getMessages().getMessage("dialog.kick-cancelled"));
                }
            });
            return;
        }

        if (!ACTION_SUBMIT.equals(action)) return;
        if (!(packet.getPayload() instanceof NBTCompound compound)) return;

        String password = compound.getStringTagValueOrDefault(FIELD_PASSWORD, "");
        String confirm = compound.getStringTagValueOrDefault(FIELD_CONFIRM, "");
        String totpCode = compound.getStringTagValueOrDefault(FIELD_TOTP, "");

        AuthenticDysnoAuth.EXECUTOR.execute(() -> handleSubmit(player, password, confirm, totpCode));
    }

    private void handleSubmit(Player player, String password, String confirm, String totpCode) {
        if (!player.isOnline() || plugin.getAuthorizationProvider().isAuthorized(player)) return;

        if (!plugin.isCaptchaSatisfied(player)) {
            player.sendMessage(plugin.getMessages().getMessage("error-captcha-required"));
            plugin.onCaptchaRequired(player);
            return;
        }

        User user = plugin.getDatabaseProvider().getByUUID(player.getUniqueId());
        if (user == null) return;

        boolean reverify = plugin.getAuthorizationProvider().isReverifyExpired(player);

        if (user.isRegistered()) {
            var hashed = user.getHashedPassword();
            var crypto = hashed == null ? null : plugin.getCryptoProvider(hashed.algo());
            if (crypto == null) {
                sendAuthDialog(player, user, reverify, plugin.getMessages().getMessage("error-password-corrupted"));
                return;
            }
            if (password.isEmpty() || !crypto.matches(password, hashed)) {
                plugin.getEventProvider().unsafeFire(
                        plugin.getEventTypes().wrongPassword,
                        new AuthenticWrongPasswordEvent<>(user, player, plugin, AuthenticationSource.LOGIN)
                );
                if (player.isOnline()) {
                    sendAuthDialog(player, user, reverify, plugin.getMessages().getMessage("error-password-wrong"));
                }
                return;
            }
            if (user.getSecret() != null && plugin.getTOTPProvider() != null) {
                int parsedCode;
                try {
                    parsedCode = Integer.parseInt(totpCode.trim().replace(" ", ""));
                } catch (NumberFormatException e) {
                    sendAuthDialog(player, user, reverify, plugin.getMessages().getMessage("totp-wrong"));
                    return;
                }
                if (!plugin.getTOTPProvider().verify(parsedCode, user.getSecret())) {
                    plugin.getEventProvider().unsafeFire(
                            plugin.getEventTypes().wrongPassword,
                            new AuthenticWrongPasswordEvent<>(user, player, plugin, AuthenticationSource.TOTP)
                    );
                    if (player.isOnline()) {
                        sendAuthDialog(player, user, reverify, plugin.getMessages().getMessage("totp-wrong"));
                    }
                    return;
                }
            }

            player.sendMessage(plugin.getMessages().getMessage("info-logged-in"));
            plugin.getAuthorizationProvider().authorize(user, player, AuthenticatedEvent.AuthenticationReason.LOGIN);
        } else {
            if (!password.equals(confirm)) {
                sendAuthDialog(player, user, false, plugin.getMessages().getMessage("error-password-not-match"));
                return;
            }
            if (!plugin.validPassword(password)) {
                sendAuthDialog(player, user, false, plugin.getMessages().getMessage("error-forbidden-password"));
                return;
            }
            var hash = plugin.getDefaultCryptoProvider().createHash(password);
            if (hash == null) {
                sendAuthDialog(player, user, false, plugin.getMessages().getMessage("error-password-too-long"));
                return;
            }
            user.setHashedPassword(hash);
            player.sendMessage(plugin.getMessages().getMessage("info-registered"));
            plugin.getAuthorizationProvider().authorize(user, player, AuthenticatedEvent.AuthenticationReason.REGISTER);
        }
    }
}
