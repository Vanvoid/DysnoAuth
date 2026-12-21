/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.paper.PaperDysnoAuth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Packet-level Inventory Hider using PacketEvents.
 * <p>
 * Hides the player's personal inventory and armor while unauthenticated without modifying
 * server-side inventory state, while explicitly allowing the active Captcha GUI window
 * (and stripping the lower personal-inventory slots inside it) and 2FA QR map projection.
 */
public final class InventoryHiderListener extends PacketListenerAbstract {

    private record CaptchaWindow(int containerId, int chestSize) {
    }

    private final PaperDysnoAuth plugin;
    private final CaptchaManager captchaManager;
    private final ConcurrentMap<UUID, CaptchaWindow> activeCaptchaWindows = new ConcurrentHashMap<>();

    public InventoryHiderListener(PaperDysnoAuth plugin, CaptchaManager captchaManager) {
        super(PacketListenerPriority.LOWEST);
        this.plugin = plugin;
        this.captchaManager = captchaManager;
    }

    public void onAuthenticated(Player player) {
        if (player == null) return;
        activeCaptchaWindows.remove(player.getUniqueId());
        if (!plugin.getConfiguration().get(ConfigurationKeys.INVENTORY_HIDER_ENABLED)) return;
        if (!plugin.getAuthorizationProvider().isAwaiting2FA(player)) {
            Bukkit.getScheduler().runTask(plugin.getBootstrap(), () -> {
                if (player.isOnline()) {
                    player.updateInventory();
                }
            });
        }
    }

    public void onQuit(UUID uuid) {
        activeCaptchaWindows.remove(uuid);
    }

    private boolean shouldHide(Player player) {
        if (player == null || !plugin.getConfiguration().get(ConfigurationKeys.INVENTORY_HIDER_ENABLED)) {
            return false;
        }
        return !plugin.getAuthorizationProvider().isAuthorized(player)
                || plugin.getAuthorizationProvider().isAwaiting2FA(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!shouldHide(player)) return;

        var type = event.getPacketType();
        if (type == PacketType.Play.Client.CLICK_WINDOW) {
            CaptchaWindow cw = activeCaptchaWindows.get(player.getUniqueId());
            if (cw != null && captchaManager.isAwaitingCaptcha(player)) {
                var click = new WrapperPlayClientClickWindow(event);
                if (click.getWindowId() == cw.containerId() && click.getSlot() < cw.chestSize()) {
                    return; // Allow clicking inside the Captcha chest GUI
                }
            }
            event.setCancelled(true);
        } else if (type == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            if (!plugin.getAuthorizationProvider().isAwaiting2FA(player)) {
                event.setCancelled(true);
            }
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled()) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!shouldHide(player)) return;

        var type = event.getPacketType();
        UUID uuid = player.getUniqueId();

        if (type == PacketType.Play.Server.OPEN_WINDOW) {
            if (captchaManager.isAwaitingCaptcha(player)) {
                var open = new WrapperPlayServerOpenWindow(event);
                activeCaptchaWindows.put(uuid, new CaptchaWindow(open.getContainerId(), CaptchaManager.GUI_SIZE));
                return;
            }
            event.setCancelled(true);
            return;
        }

        if (type == PacketType.Play.Server.CLOSE_WINDOW) {
            var close = new WrapperPlayServerCloseWindow(event);
            CaptchaWindow cw = activeCaptchaWindows.get(uuid);
            if (cw != null && close.getWindowId() == cw.containerId()) {
                activeCaptchaWindows.remove(uuid, cw);
                return;
            }
            if (!captchaManager.isAwaitingCaptcha(player)) {
                event.setCancelled(true);
            }
            return;
        }

        if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            var itemsPacket = new WrapperPlayServerWindowItems(event);
            CaptchaWindow cw = activeCaptchaWindows.get(uuid);
            if (cw != null && itemsPacket.getWindowId() == cw.containerId()) {
                List<ItemStack> items = itemsPacket.getItems();
                List<ItemStack> masked = new ArrayList<>(items.size());
                for (int i = 0; i < items.size(); i++) {
                    masked.add(i < cw.chestSize() ? items.get(i) : ItemStack.EMPTY);
                }
                itemsPacket.setItems(masked);
                itemsPacket.setCarriedItem(ItemStack.EMPTY);
                event.markForReEncode(true);
                return;
            }
            if (itemsPacket.getWindowId() == 0) {
                List<ItemStack> items = itemsPacket.getItems();
                List<ItemStack> masked = new ArrayList<>(items.size());
                boolean awaiting2fa = plugin.getAuthorizationProvider().isAwaiting2FA(player);
                for (int i = 0; i < items.size(); i++) {
                    if (awaiting2fa && i == 36 && items.get(i).getType() == ItemTypes.FILLED_MAP) {
                        masked.add(items.get(i));
                    } else {
                        masked.add(ItemStack.EMPTY);
                    }
                }
                itemsPacket.setItems(masked);
                itemsPacket.setCarriedItem(ItemStack.EMPTY);
                event.markForReEncode(true);
                return;
            }
            event.setCancelled(true);
            return;
        }

        if (type == PacketType.Play.Server.SET_SLOT) {
            var setSlot = new WrapperPlayServerSetSlot(event);
            if (plugin.getAuthorizationProvider().isAwaiting2FA(player)
                    && setSlot.getWindowId() == 0
                    && setSlot.getSlot() == 36
                    && setSlot.getItem().getType() == ItemTypes.FILLED_MAP) {
                return; // Allow 2FA QR code map in slot 36
            }
            CaptchaWindow cw = activeCaptchaWindows.get(uuid);
            if (cw != null && setSlot.getWindowId() == cw.containerId()) {
                if (setSlot.getSlot() >= cw.chestSize()) {
                    setSlot.setItem(ItemStack.EMPTY);
                    event.markForReEncode(true);
                }
                return;
            }
            if (setSlot.getWindowId() == 0) {
                setSlot.setItem(ItemStack.EMPTY);
                event.markForReEncode(true);
                return;
            }
            event.setCancelled(true);
        }
    }
}
