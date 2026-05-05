package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AuraVfxService {
    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private int tick;

    public AuraVfxService(JavaPlugin plugin, WeaponRegistry weaponRegistry) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            tick++;
            for (Player player : Bukkit.getOnlinePlayers()) {
                WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
                if (def == null) {
                    continue;
                }
                spawnAura(player, def.id());
            }
        }, 1L, 2L);
    }

    private void spawnAura(Player player, String weaponId) {
        Location base = player.getLocation().add(0, 1.0, 0);
        double t = tick * 0.14;
        double yWave = 0.55 + 0.25 * Math.sin(t * 1.6);
        double radius = 0.85 + 0.15 * Math.sin(t * 1.2);

        for (int i = 0; i < 4; i++) {
            double phase = t + (i * Math.PI / 2);
            double x = Math.cos(phase) * radius;
            double z = Math.sin(phase) * radius;
            Location p = base.clone().add(x, yWave + (i * 0.12), z);
            spawnWeaponParticle(player, weaponId, p);
        }

        double footRadius = 1.12 + 0.08 * Math.sin(t * 0.9);
        for (int j = 0; j < 28; j++) {
            double a = (2 * Math.PI * j) / 28.0 + t * 0.5;
            double x = Math.cos(a) * footRadius;
            double z = Math.sin(a) * footRadius;
            Location ring = player.getLocation().add(x, 0.12, z);
            player.getWorld().spawnParticle(Particle.ENCHANT, ring, 1, 0, 0.05, 0, 0);
            spawnWeaponParticle(player, weaponId, ring.clone().add(0, 0.08, 0));
        }

        if (tick % 6 == 0) {
            for (int k = 0; k < 8; k++) {
                double h = k / 7.0 * 2.1;
                Location col = player.getLocation().add(0, h, 0);
                spawnWeaponParticle(player, weaponId, col.clone().add(Math.cos(t + k) * 0.35, 0, Math.sin(t + k) * 0.35));
            }
        }
    }

    private void spawnWeaponParticle(Player player, String weaponId, Location loc) {
        switch (weaponId) {
            case "warmace" -> dust(player, loc, Color.fromRGB(245, 245, 245));
            case "voidbreaker" -> dust(player, loc, Color.fromRGB(150, 90, 255));
            case "darkborn_spear" -> dust(player, loc, Color.fromRGB(50, 30, 70));
            case "lightborn_spear" -> dust(player, loc, Color.fromRGB(255, 232, 120));
            case "excalibur" -> dust(player, loc, Color.fromRGB(130, 225, 255));
            case "leviathans_blade" -> dust(player, loc, Color.fromRGB(75, 175, 255));
            default -> player.getWorld().spawnParticle(Particle.ENCHANT, loc, 1, 0, 0, 0, 0);
        }
    }

    private void dust(Player player, Location location, Color color) {
        Particle.DustOptions options = new Particle.DustOptions(color, 1.15f);
        player.getWorld().spawnParticle(Particle.DUST, location, 1, 0.02, 0.02, 0.02, 0.0, options);
    }
}
