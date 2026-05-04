package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class HudService {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private final CooldownService cooldowns;

    public HudService(JavaPlugin plugin, WeaponRegistry weaponRegistry, CooldownService cooldowns) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
        this.cooldowns = cooldowns;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                WeaponDefinition weapon = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
                if (weapon == null) {
                    continue;
                }
                String a1 = weapon.id() + ":a1";
                String a2 = weapon.id() + ":a2";
                long a1Left = cooldowns.millisLeft(player.getUniqueId(), a1);
                long a2Left = cooldowns.millisLeft(player.getUniqueId(), a2);
                String text = "<dark_gray>✦</dark_gray> " + WeaponDefinition.gradientName(weapon.id())
                        + " <dark_gray>•</dark_gray> "
                        + "<gradient:#ffd66b:#ff9f6b>A1</gradient> <gray>" + abilityLabel(weapon.id(), true) + "</gray> <white>" + format(a1Left) + "</white>"
                        + " <dark_gray>•</dark_gray> "
                        + "<gradient:#8cf2ff:#cf8dff>A2</gradient> <gray>" + abilityLabel(weapon.id(), false) + "</gray> <white>" + format(a2Left) + "</white>";
                player.sendActionBar(MM.deserialize(text));
            }
        }, 20L, 10L);
    }

    public void abilitySubtitle(Player player, String title, String sub) {
        String text = "<dark_gray>✧</dark_gray> <gradient:#6af7ff:#ff89f7>" + title + "</gradient> <dark_gray>—</dark_gray> <gray>" + sub + "</gray>";
        player.sendActionBar(MM.deserialize(text));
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
            case "darkborn_spear" -> a1 ? "Eclipse Vortex" : "Dark Spiral";
            case "lightborn_spear" -> a1 ? "Solar Burst" : "Luminous Mark";
            case "excalibur" -> a1 ? "King's Order" : "Blade of Judgement";
            case "leviathans_blade" -> a1 ? "Tidal Surge" : "Ocean's Pressure";
            default -> a1 ? "Ability 1" : "Ability 2";
        };
    }
}
