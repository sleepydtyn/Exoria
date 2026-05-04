package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;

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
                String text = WeaponDefinition.gradientName(weapon.id()) + " <dark_gray>◆</dark_gray> "
                        + "<gradient:#ffd66b:#ff9f6b>A1</gradient><gray>(S+LMB)</gray> <white>" + format(a1Left) + "</white>"
                        + " <dark_gray>•</dark_gray> "
                        + "<gradient:#8cf2ff:#cf8dff>A2</gradient><gray>(S+RMB)</gray> <white>" + format(a2Left) + "</white>";
                player.sendActionBar(MM.deserialize(text));
            }
        }, 20L, 10L);
    }

    public void abilitySubtitle(Player player, String title, String sub) {
        player.showTitle(Title.title(
                MM.deserialize("<gradient:#6af7ff:#ff89f7>" + title + "</gradient>"),
                MM.deserialize("<gray>" + sub + "</gray>"),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1600), Duration.ofMillis(400))
        ));
    }

    private String format(long millisLeft) {
        if (millisLeft <= 0) {
            return "READY";
        }
        return String.format("%.1fs", millisLeft / 1000.0);
    }
}
