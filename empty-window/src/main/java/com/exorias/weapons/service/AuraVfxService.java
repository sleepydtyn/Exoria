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
        double radius = 0.75 + 0.12 * Math.sin(t * 1.2);

        for (int i = 0; i < 2; i++) {
            double phase = t + (i * Math.PI);
            double x = Math.cos(phase) * radius;
            double z = Math.sin(phase) * radius;
            Location p = base.clone().add(x, yWave + (i * 0.18), z);
            spawnWeaponParticle(player, weaponId, p);
        }

        if (tick % 10 == 0) {
            for (int j = 0; j < 18; j++) {
                double a = (2 * Math.PI * j) / 18.0 + t;
                double x = Math.cos(a) * 1.05;
                double z = Math.sin(a) * 1.05;
                Location ring = player.getLocation().add(x, 0.15, z);
                player.getWorld().spawnParticle(Particle.ENCHANT, ring, 1, 0, 0, 0, 0);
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
