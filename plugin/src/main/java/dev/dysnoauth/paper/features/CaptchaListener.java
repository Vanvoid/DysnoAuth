/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Bukkit listener for GUI Inventory Captcha clicks, closes, and cleanup.
 */
public final class CaptchaListener implements Listener {

    private final CaptchaManager captchaManager;

    public CaptchaListener(CaptchaManager captchaManager) {
        this.captchaManager = captchaManager;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof CaptchaManager.CaptchaHolder holder)) return;

        event.setCancelled(true);
        if (!holder.playerId().equals(player.getUniqueId())) return;
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= CaptchaManager.GUI_SIZE) return;

        captchaManager.handleClick(player, holder, rawSlot);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (event.getInventory().getHolder() instanceof CaptchaManager.CaptchaHolder) {
            captchaManager.reopenIfAwaiting(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        captchaManager.cleanup(event.getPlayer().getUniqueId());
    }
}
