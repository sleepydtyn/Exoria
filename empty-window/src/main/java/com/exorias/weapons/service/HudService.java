package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HudService {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private final CooldownService cooldowns;

    /** Brief action-bar override when an ability successfully activates (ms epoch end time). */
    private final Map<UUID, Long> activationFlashUntil = new ConcurrentHashMap<>();
    private final Map<UUID, String> activationFlashText = new ConcurrentHashMap<>();

    public HudService(JavaPlugin plugin, WeaponRegistry weaponRegistry, CooldownService cooldowns) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
        this.cooldowns = cooldowns;
    }

    /**
     * Shows a short flash on the action bar so players see which ability fired (does not replace cooldown HUD for long).
     */
    public void pingAbility(Player player, String miniMessageLine) {
        setOverride(player, miniMessageLine, 950L);
    }

    /**
     * Overrides action bar text for a duration without spamming pings.
     */
    public void setOverride(Player player, String miniMessageLine, long durationMillis) {
        UUID id = player.getUniqueId();
        activationFlashText.put(id, miniMessageLine);
        activationFlashUntil.put(id, System.currentTimeMillis() + durationMillis);
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            for (Player player : Bukkit.getOnlinePlayers()) {
                UUID uid = player.getUniqueId();
                Long flashUntil = activationFlashUntil.get(uid);
                if (flashUntil != null && now < flashUntil) {
                    String line = activationFlashText.get(uid);
                    if (line != null) {
                        player.sendActionBar(MM.deserialize(line));
                    }
                    continue;
                }
                activationFlashUntil.remove(uid);
                activationFlashText.remove(uid);

                WeaponDefinition weapon = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
                if (weapon == null) {
                    continue;
                }
                String a1 = weapon.id() + ":a1";
                String a2 = weapon.id() + ":a2";
                long a1Left = cooldowns.millisLeft(uid, a1);
                long a2Left = cooldowns.millisLeft(uid, a2);
                String wid = weapon.id();
                String text = "<dark_gray>✦</dark_gray> " + WeaponDefinition.gradientName(wid)
                        + " <dark_gray>•</dark_gray> "
                        + WeaponDefinition.themedSpan(wid, "A1") + " " + WeaponDefinition.themedSpan(wid, abilityLabel(wid, true)) + " <white>" + format(a1Left) + "</white>"
                        + " <dark_gray>•</dark_gray> "
                        + WeaponDefinition.themedSpan(wid, "A2") + " " + WeaponDefinition.themedSpan(wid, abilityLabel(wid, false)) + " <white>" + format(a2Left) + "</white>";
                player.sendActionBar(MM.deserialize(text));
            }
        }, 20L, 20L);
    }

    private String format(long millisLeft) {
        if (millisLeft <= 0) {
            return "<green>READY</green>";
        }
        return String.format("<yellow>%.1fs</yellow>", millisLeft / 1000.0);
    }

    private String abilityLabel(String weaponId, boolean a1) {
        return switch (weaponId) {
            case "warmace" -> a1 ? "Air Dash" : "Galactic Chain";
            case "voidbreaker" -> a1 ? "Void Pull" : "Void Mark";
            case "darkborn_spear" -> a1 ? "Tyrant's Order" : "Void Zenith";
            case "lightborn_spear" -> a1 ? "Gilded Comet" : "Aegis Bloom";
            case "excalibur" -> a1 ? "King's Order" : "Blade of Judgement";
            case "leviathans_blade" -> a1 ? "Abyssal Skewer" : "Depth Collapse";
            case "poison_trident" -> a1 ? "Venom Thrust" : "Toxic Bloom";
            case "worldsplitter_axe" -> a1 ? "Worldslice" : "Ruin’s Edge";
            default -> a1 ? "Ability 1" : "Ability 2";
        };
    }
}
