/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import co.aikar.commands.BukkitCommandIssuer;
import co.aikar.commands.CommandIssuer;
import co.aikar.commands.CommandManager;
import co.aikar.commands.PaperCommandManager;
import com.github.retrooper.packetevents.PacketEvents;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import net.kyori.adventure.audience.Audience;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.CustomChart;
import org.bstats.charts.SimplePie;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.Logger;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.api.event.exception.EventCancelledException;
import dev.dysnoauth.common.AuthenticDysnoAuth;
import dev.dysnoauth.common.SLF4JLogger;
import dev.dysnoauth.common.image.AuthenticImageProjector;
import dev.dysnoauth.common.util.CancellableTask;
import dev.dysnoauth.paper.features.AntiGhostGuard;
import dev.dysnoauth.paper.features.CaptchaListener;
import dev.dysnoauth.paper.features.CaptchaManager;
import dev.dysnoauth.paper.features.DysnoPlaceholderExpansion;
import dev.dysnoauth.paper.features.InventoryHiderListener;
import dev.dysnoauth.paper.features.LoginDialogHandler;
import dev.dysnoauth.paper.features.PaperImageProjector;
import dev.dysnoauth.paper.features.PortalStuckFixListener;
import dev.dysnoauth.paper.protocol.PacketListener;

import java.io.File;
import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static dev.dysnoauth.common.config.ConfigurationKeys.DEBUG;

public class PaperDysnoAuth extends AuthenticDysnoAuth<Player, World> {

    private final PaperBootstrap bootstrap;
    private final ConcurrentMap<UUID, User> userCache = new ConcurrentHashMap<>();
    private PaperListeners listeners;
    private AntiGhostGuard antiGhostGuard;
    private CaptchaManager captchaManager;
    private InventoryHiderListener inventoryHiderListener;
    private LoginDialogHandler loginDialogHandler;
    private PortalStuckFixListener portalStuckFixListener;
    private DysnoPlaceholderExpansion placeholderExpansion;
    private boolean started;

    public PaperDysnoAuth(PaperBootstrap bootstrap) {
        this.bootstrap = bootstrap;
        this.started = false;

        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(bootstrap));
        PacketEvents.getAPI().getSettings()
                .checkForUpdates(false)
                .bStats(false);
        PacketEvents.getAPI().load();
    }

    public PaperBootstrap getBootstrap() {
        return bootstrap;
    }

    public AntiGhostGuard getAntiGhostGuard() {
        return antiGhostGuard;
    }

    public CaptchaManager getCaptchaManager() {
        return captchaManager;
    }

    public @Nullable User getCachedUser(UUID uuid) {
        return userCache.get(uuid);
    }

    @Override
    public void onUserUpdated(@Nullable User user) {
        if (user != null) {
            userCache.put(user.getUuid(), user);
        }
    }

    public void evictCachedUser(UUID uuid) {
        userCache.remove(uuid);
    }

    @Override
    public boolean isCaptchaSatisfied(Player player) {
        return captchaManager == null || captchaManager.isCaptchaSatisfied(player);
    }

    @Override
    public void onCaptchaRequired(Player player) {
        if (captchaManager == null || player == null) return;
        User user = getCachedUser(player.getUniqueId());
        captchaManager.startCaptcha(player, () -> sendAuthDialogIfSupported(player, user));
    }

    @Override
    public boolean shouldSuppressAuthPrompt(Player player) {
        return captchaManager != null && !captchaManager.isCaptchaSatisfied(player);
    }

    @Override
    public boolean shouldSuppressAuthTitle(Player player) {
        if (shouldSuppressAuthPrompt(player)) {
            return true;
        }
        return loginDialogHandler != null && loginDialogHandler.canUseDialogs(player);
    }

    public void promptPlayerLoginOrCaptcha(Player player, @Nullable User user) {
        if (user == null) {
            user = getDatabaseProvider().getByUUID(player.getUniqueId());
        }
        onUserUpdated(user);
        User finalUser = user;
        if (captchaManager != null && captchaManager.requiresCaptcha(player, finalUser)) {
            Bukkit.getScheduler().runTaskLater(bootstrap, () -> {
                if (!player.isOnline() || getAuthorizationProvider().isAuthorized(player)) return;
                captchaManager.startCaptcha(player, () -> sendAuthDialogIfSupported(player, finalUser));
            }, 3L);
        } else {
            Bukkit.getScheduler().runTaskLater(bootstrap, () -> sendAuthDialogIfSupported(player, finalUser), 4L);
        }
    }

    private void sendAuthDialogIfSupported(Player player, @Nullable User user) {
        if (!player.isOnline() || getAuthorizationProvider().isAuthorized(player)) {
            return;
        }
        if (user == null) {
            user = getCachedUser(player.getUniqueId());
        }
        if (user == null) return;
        if (loginDialogHandler != null && loginDialogHandler.canUseDialogs(player)) {
            boolean reverify = getAuthorizationProvider().isReverifyExpired(player);
            loginDialogHandler.sendAuthDialog(player, user, reverify, null);
        } else {
            getAuthorizationProvider().sendPromptNow(player);
        }
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        return bootstrap.getResource(name);
    }

    @Override
    public File getDataFolder() {
        return bootstrap.getDataFolder();
    }

    @Override
    public String getVersion() {
        return bootstrap.getPluginMeta().getVersion();
    }

    @Override
    public boolean isPresent(UUID uuid) {
        return Bukkit.getPlayer(uuid) != null;
    }

    @Override
    public Player getPlayerForUUID(UUID uuid) {
        return Bukkit.getPlayer(uuid);
    }

    @Override
    protected PaperPlatformHandle providePlatformHandle() {
        return new PaperPlatformHandle(this);
    }

    @Override
    protected Logger provideLogger() {
        return new SLF4JLogger(bootstrap.getSLF4JLogger(), () -> getConfiguration().get(DEBUG));
    }

    @Override
    public CommandManager<?, ?, ?, ?, ?, ?> provideManager() {
        return new PaperCommandManager(bootstrap);
    }

    @Override
    protected boolean mainThread() {
        return Bukkit.isPrimaryThread() && started;
    }

    @Override
    public Player getPlayerFromIssuer(CommandIssuer issuer) {
        var bukkitIssuer = (BukkitCommandIssuer) issuer;
        return bukkitIssuer.getPlayer();
    }

    @Override
    protected void disable() {
        PacketEvents.getAPI().terminate();
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
        }
        if (antiGhostGuard != null) {
            antiGhostGuard.clear();
        }
        userCache.clear();
        if (getDatabaseProvider() == null) return;

        super.disable();
    }

    @Override
    protected void enable() {
        logger = provideLogger();

        if (Bukkit.getOnlineMode()) {
            getLogger().error("!!! The server is running in online mode! DysnoAuth won't start unless online-mode is false in server.properties !!!");
            disable();
            return;
        }

        if (Bukkit.getServerConfig().isProxyEnabled()) {
            getLogger().error("!!! This server has proxy forwarding enabled! DysnoAuth is designed for standalone Paper/Purpur servers !!!");
            disable();
            return;
        }

        try {
            super.enable();
        } catch (ShutdownException e) {
            return;
        }

        antiGhostGuard = new AntiGhostGuard(this);
        captchaManager = new CaptchaManager(this);
        inventoryHiderListener = new InventoryHiderListener(this, captchaManager);
        loginDialogHandler = new LoginDialogHandler(this);
        portalStuckFixListener = new PortalStuckFixListener(this);

        var provider = getEventProvider();
        provider.subscribe(provider.getTypes().authenticated, event -> {
            var player = event.getPlayer();
            if (player == null) return;
            if (event.getUser() != null) {
                onUserUpdated(event.getUser());
            }
            Bukkit.getScheduler().runTask(bootstrap, () -> {
                if (player.isOnline()) {
                    player.setInvisible(false);
                }
            });
            inventoryHiderListener.onAuthenticated(player);
        });

        listeners = new PaperListeners(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(listeners, bootstrap);
        pm.registerEvents(new Blockers(this), bootstrap);
        pm.registerEvents(new CaptchaListener(captchaManager), bootstrap);
        pm.registerEvents(portalStuckFixListener, bootstrap);

        var peEvents = PacketEvents.getAPI().getEventManager();
        peEvents.registerListener(new PacketListener(listeners));
        peEvents.registerListener(inventoryHiderListener);
        peEvents.registerListener(loginDialogHandler);

        PacketEvents.getAPI().init();

        if (pluginPresent("PlaceholderAPI")) {
            placeholderExpansion = new DysnoPlaceholderExpansion(this);
            if (placeholderExpansion.register()) {
                getLogger().info("PlaceholderAPI detected, registered %dysnoauth_*% expansion.");
            }
        }

        started = true;
    }

    @Override
    public void onExit(Player player) {
        super.onExit(player);
        if (inventoryHiderListener != null && player != null) {
            inventoryHiderListener.onQuit(player.getUniqueId());
        }
    }

    @Override
    public void authorize(Player player, User user, Audience audience) {
        try {
            var location = listeners.getSpawnLocationCache().getIfPresent(player.getUniqueId());

            if (location == null) {
                var world = getServerHandler().chooseLobbyServer(user, player, true, false);

                if (world == null) {
                    getPlatformHandle().kick(player, getMessages().getMessage("kick-no-lobby"));
                    return;
                }

                location = world.getSpawnLocation();
            } else {
                listeners.getSpawnLocationCache().invalidate(player.getUniqueId());
            }

            if (portalStuckFixListener != null) {
                location = portalStuckFixListener.ensureSafeFromPortal(location);
            }

            var finalLocation = location;
            PaperUtil.runSyncAndWait(() -> player.teleportAsync(finalLocation), this);

        } catch (EventCancelledException ignored) {
        }
    }

    @Override
    public CancellableTask delay(Runnable runnable, long delayInMillis) {
        long ticks = Math.max(1L, delayInMillis / 50L);
        var task = Bukkit.getScheduler().runTaskLaterAsynchronously(bootstrap, runnable, ticks);
        return task::cancel;
    }

    @Override
    public CancellableTask repeat(Runnable runnable, long delayInMillis, long repeatInMillis) {
        long delayTicks = Math.max(0L, delayInMillis / 50L);
        long repeatTicks = Math.max(1L, repeatInMillis / 50L);
        var task = Bukkit.getScheduler().runTaskTimerAsynchronously(bootstrap, runnable, delayTicks, repeatTicks);
        return task::cancel;
    }

    @Override
    public boolean pluginPresent(String pluginName) {
        return Bukkit.getPluginManager().isPluginEnabled(pluginName);
    }

    @Override
    protected AuthenticImageProjector<Player, World> provideImageProjector() {
        return new PaperImageProjector(this);
    }

    @Override
    protected void initMetrics(CustomChart... charts) {
        var metrics = new Metrics(bootstrap, 17915);
        for (var chart : charts) {
            metrics.addCustomChart(chart);
        }
        metrics.addCustomChart(new SimplePie("platform", () -> "Paper"));
    }

    @Override
    protected void shutdownProxy(int code) {
        bootstrap.disable();
        bootstrap.getServer().shutdown();
        throw new ShutdownException();
    }

    @Override
    public Audience getAudienceFromIssuer(CommandIssuer issuer) {
        return ((BukkitCommandIssuer) issuer).getIssuer();
    }
}
