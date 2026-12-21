/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.paper.PaperDysnoAuth;

/**
 * Prevents unauthenticated players from remaining stuck inside Nether/End portal blocks,
 * which otherwise blocks chat input and dialogs on the Minecraft client.
 */
public final class PortalStuckFixListener implements Listener {

    private final PaperDysnoAuth plugin;

    public PortalStuckFixListener(PaperDysnoAuth plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfiguration().get(ConfigurationKeys.PORTAL_STUCK_FIX_ENABLED)) return;

        Player player = event.getPlayer();
        if (plugin.getAuthorizationProvider().isAuthorized(player)) return;

        Location current = player.getLocation();
        if (isInsidePortal(current)) {
            Location safe = findSafeOutsidePortal(current);
            player.teleportAsync(safe);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAuthorizationProvider().isAuthorized(player)
                || plugin.getAuthorizationProvider().isAwaiting2FA(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (!plugin.getAuthorizationProvider().isAuthorized(player)
                    || plugin.getAuthorizationProvider().isAwaiting2FA(player)) {
                event.setCancelled(true);
            }
        }
    }

    public Location ensureSafeFromPortal(Location location) {
        if (!plugin.getConfiguration().get(ConfigurationKeys.PORTAL_STUCK_FIX_ENABLED)) {
            return location;
        }
        if (isInsidePortal(location)) {
            return findSafeOutsidePortal(location);
        }
        return location;
    }

    private boolean isInsidePortal(Location location) {
        if (location.getWorld() == null) return false;
        Material feet = location.getBlock().getType();
        Material head = location.clone().add(0, 1, 0).getBlock().getType();
        return isPortalMaterial(feet) || isPortalMaterial(head);
    }

    private boolean isPortalMaterial(Material material) {
        return material == Material.NETHER_PORTAL || material == Material.END_PORTAL;
    }

    private Location findSafeOutsidePortal(Location origin) {
        for (int radius = 1; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dy = -1; dy <= 2; dy++) {
                        Location candidate = origin.clone().add(dx, dy, dz);
                        if (isSafeStandingSpot(candidate)) {
                            candidate.setX(candidate.getBlockX() + 0.5);
                            candidate.setZ(candidate.getBlockZ() + 0.5);
                            return candidate;
                        }
                    }
                }
            }
        }
        return origin.getWorld().getSpawnLocation();
    }

    private boolean isSafeStandingSpot(Location location) {
        Block feet = location.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        Block ground = feet.getRelative(0, -1, 0);
        if (isPortalMaterial(feet.getType()) || isPortalMaterial(head.getType())) {
            return false;
        }
        return feet.isPassable() && head.isPassable() && ground.getType().isSolid() && !isPortalMaterial(ground.getType());
    }
}
