/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.DysnoAuthAPI;
import dev.dysnoauth.api.provider.DysnoAuthProvider;

public class PaperBootstrap extends JavaPlugin implements DysnoAuthProvider<Player, World> {

    private PaperDysnoAuth dysnoAuth;

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(@NotNull String worldName, @Nullable String id) {
        return id != null && id.equals("void") ? new VoidWorldGenerator() : null;
    }

    @Override
    public void onLoad() {
        getLogger().info("Analyzing Paper setup...");

        try {
            var adventureClass = Class.forName("net.kyori.adventure.audience.Audience");
            if (!adventureClass.isAssignableFrom(Player.class)) {
                throw new ClassNotFoundException();
            }
        } catch (ClassNotFoundException e) {
            unsupportedSetup();
            return;
        }

        getLogger().info("Detected Adventure-compatible server distribution - " + getServer().getName() + " " + getServer().getVersion());
        dysnoAuth = new PaperDysnoAuth(this);
    }

    @Override
    public void onEnable() {
        if (dysnoAuth == null) return;
        getLogger().info("Bootstrapping DysnoAuth...");
        dysnoAuth.enable();
        if (isEnabled()) {
            Bukkit.getServicesManager().register(DysnoAuthAPI.class, dysnoAuth, this, ServicePriority.Normal);
        }
    }

    private void unsupportedSetup() {
        getLogger().severe("***********************************************************");
        getLogger().severe("Detected an unsupported server distribution. Please use Paper/Purpur 26.x. SPIGOT IS NOT SUPPORTED!");
        getLogger().severe("***********************************************************");
        setEnabled(false);
    }

    @Override
    public void onDisable() {
        if (dysnoAuth != null) {
            Bukkit.getServicesManager().unregisterAll(this);
            dysnoAuth.disable();
        }
    }

    @Override
    public PaperDysnoAuth getDysnoAuth() {
        return dysnoAuth;
    }

    protected void disable() {
        setEnabled(false);
    }
}
