/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper.features;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import dev.dysnoauth.api.database.User;
import dev.dysnoauth.common.config.ConfigurationKeys;
import dev.dysnoauth.common.util.GeneralUtil;
import dev.dysnoauth.paper.PaperDysnoAuth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Anti-bot GUI Inventory Captcha manager.
 */
public final class CaptchaManager {

    public enum Mode {
        REGISTER,
        LOGIN,
        BOTH,
        NONE
    }

    private record CaptchaTarget(Material material, String label) {
    }

    private static final List<CaptchaTarget> CANDIDATES = List.of(
            new CaptchaTarget(Material.EMERALD, "Emerald"),
            new CaptchaTarget(Material.DIAMOND, "Diamond"),
            new CaptchaTarget(Material.GOLD_INGOT, "Gold Ingot"),
            new CaptchaTarget(Material.APPLE, "Apple"),
            new CaptchaTarget(Material.COMPASS, "Compass"),
            new CaptchaTarget(Material.NETHER_STAR, "Nether Star"),
            new CaptchaTarget(Material.SLIME_BALL, "Slime Ball"),
            new CaptchaTarget(Material.AMETHYST_SHARD, "Amethyst Shard")
    );

    public static final int GUI_SIZE = 27;

    private final PaperDysnoAuth plugin;
    private final Map<UUID, CaptchaSession> activeSessions = new ConcurrentHashMap<>();
    private final Set<UUID> passedPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> failedAttempts = new ConcurrentHashMap<>();

    public CaptchaManager(PaperDysnoAuth plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled() {
        return plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_ENABLED) && getMode() != Mode.NONE;
    }

    public Mode getMode() {
        String raw = plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_MODE);
        if (raw == null) return Mode.REGISTER;
        try {
            return Mode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Mode.REGISTER;
        }
    }

    public boolean requiresCaptcha(Player player, @Nullable User user) {
        if (!isEnabled()) return false;
        if (passedPlayers.contains(player.getUniqueId())) return false;
        if (plugin.fromFloodgate(player.getUniqueId())
                && plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_BYPASS_BEDROCK)) {
            return false;
        }
        if (user != null && user.autoLoginEnabled()
                && plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_BYPASS_PREMIUM)) {
            return false;
        }
        boolean registered = user != null && user.isRegistered();
        return switch (getMode()) {
            case REGISTER -> !registered;
            case LOGIN -> registered;
            case BOTH -> true;
            case NONE -> false;
        };
    }

    public boolean isCaptchaSatisfied(Player player) {
        if (player == null) return true;
        if (plugin.getAuthorizationProvider().isAuthorized(player)) return true;
        if (!isEnabled()) return true;
        if (passedPlayers.contains(player.getUniqueId())) return true;
        if (plugin.fromFloodgate(player.getUniqueId())
                && plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_BYPASS_BEDROCK)) {
            return true;
        }
        User cached = plugin.getCachedUser(player.getUniqueId());
        if (cached != null && cached.autoLoginEnabled()
                && plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_BYPASS_PREMIUM)) {
            return true;
        }
        return switch (getMode()) {
            case NONE -> true;
            case REGISTER -> cached != null && cached.isRegistered();
            case LOGIN -> cached != null && !cached.isRegistered();
            case BOTH -> false;
        };
    }

    public boolean isAwaitingCaptcha(Player player) {
        return player != null && activeSessions.containsKey(player.getUniqueId());
    }

    public void startCaptcha(Player player, @Nullable Runnable onPassed) {
        if (player == null || !player.isOnline()) return;

        List<CaptchaTarget> shuffledTargets = new ArrayList<>(CANDIDATES);
        Collections.shuffle(shuffledTargets, ThreadLocalRandom.current());
        CaptchaTarget target = shuffledTargets.get(0);

        int targetSlot = ThreadLocalRandom.current().nextInt(GUI_SIZE);
        CaptchaHolder holder = new CaptchaHolder(player.getUniqueId(), targetSlot, target.material(), target.label());

        Component title = GeneralUtil.formatComponent(
                plugin.getMessages().getMessage("captcha-gui-title"),
                Map.of("%item%", target.label())
        );
        Inventory gui = Bukkit.createInventory(holder, GUI_SIZE, title);
        holder.setInventory(gui);

        ItemStack filler = namedItem(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "));
        for (int i = 0; i < GUI_SIZE; i++) {
            gui.setItem(i, filler);
        }

        // Place target item
        gui.setItem(targetSlot, namedItem(
                target.material(),
                Component.text(target.label(), NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
        ));

        // Place decoy items in distinct random slots
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < GUI_SIZE; i++) {
            if (i != targetSlot) slots.add(i);
        }
        Collections.shuffle(slots, ThreadLocalRandom.current());
        int decoyCount = Math.min(5, shuffledTargets.size() - 1);
        for (int i = 0; i < decoyCount; i++) {
            CaptchaTarget decoy = shuffledTargets.get(i + 1);
            gui.setItem(slots.get(i), namedItem(
                    decoy.material(),
                    Component.text(decoy.label(), NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
            ));
        }

        activeSessions.put(player.getUniqueId(), new CaptchaSession(holder, onPassed));

        Runnable openTask = () -> {
            if (!player.isOnline()) return;
            player.clearTitle();
            player.openInventory(gui);
            player.sendMessage(plugin.getMessages().getMessage("captcha-prompt", "%item%", target.label()));
        };
        if (Bukkit.isPrimaryThread()) {
            openTask.run();
        } else {
            Bukkit.getScheduler().runTask(plugin.getBootstrap(), openTask);
        }
    }

    public void reopenIfAwaiting(Player player) {
        CaptchaSession session = activeSessions.get(player.getUniqueId());
        if (session == null || !player.isOnline() || plugin.getAuthorizationProvider().isAuthorized(player)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin.getBootstrap(), () -> {
            CaptchaSession latest = activeSessions.get(player.getUniqueId());
            if (latest != null && player.isOnline() && !plugin.getAuthorizationProvider().isAuthorized(player)) {
                player.openInventory(latest.holder().getInventory());
            }
        }, 5L);
    }

    public void handleClick(Player player, CaptchaHolder holder, int rawSlot) {
        UUID uuid = player.getUniqueId();
        CaptchaSession session = activeSessions.get(uuid);
        if (session == null || !session.holder().equals(holder)) {
            return;
        }

        if (rawSlot == holder.targetSlot()) {
            passedPlayers.add(uuid);
            activeSessions.remove(uuid);
            failedAttempts.remove(uuid);
            player.closeInventory();
            player.sendMessage(plugin.getMessages().getMessage("captcha-success"));
            if (session.onPassed() != null) {
                session.onPassed().run();
            }
            return;
        }

        int maxAttempts = plugin.getConfiguration().get(ConfigurationKeys.CAPTCHA_MAX_ATTEMPTS);
        int attempts = failedAttempts.merge(uuid, 1, Integer::sum);
        if (maxAttempts > 0 && attempts >= maxAttempts) {
            cleanup(uuid);
            player.kick(plugin.getMessages().getMessage("kick-captcha-failed"));
            return;
        }

        String remaining = maxAttempts > 0 ? String.valueOf(maxAttempts - attempts) : "∞";
        player.sendMessage(plugin.getMessages().getMessage("captcha-wrong", "%attempts_left%", remaining));
        startCaptcha(player, session.onPassed());
    }

    public void cleanup(UUID uuid) {
        activeSessions.remove(uuid);
        passedPlayers.remove(uuid);
        failedAttempts.remove(uuid);
    }

    private static ItemStack namedItem(Material material, Component displayName) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(displayName);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public record CaptchaSession(CaptchaHolder holder, @Nullable Runnable onPassed) {
    }

    public static final class CaptchaHolder implements InventoryHolder {
        private final UUID playerId;
        private final int targetSlot;
        private final Material targetMaterial;
        private final String targetLabel;
        private Inventory inventory;

        public CaptchaHolder(UUID playerId, int targetSlot, Material targetMaterial, String targetLabel) {
            this.playerId = playerId;
            this.targetSlot = targetSlot;
            this.targetMaterial = targetMaterial;
            this.targetLabel = targetLabel;
        }

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        public UUID playerId() {
            return playerId;
        }

        public int targetSlot() {
            return targetSlot;
        }

        public Material targetMaterial() {
            return targetMaterial;
        }

        public String targetLabel() {
            return targetLabel;
        }
    }
}
