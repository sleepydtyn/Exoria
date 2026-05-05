package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.Map;
import java.util.UUID;

public class GlowService {
    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private final Map<String, NamedTextColor> colors = Map.of(
            "warmace", NamedTextColor.WHITE,
            "voidbreaker", NamedTextColor.DARK_PURPLE,
            "darkborn_spear", NamedTextColor.BLACK,
            "lightborn_spear", NamedTextColor.YELLOW,
            "excalibur", NamedTextColor.AQUA,
            "leviathans_blade", NamedTextColor.BLUE,
            "poseidons_trident", NamedTextColor.BLUE,
            "worldsplitter_axe", NamedTextColor.DARK_GRAY
    );

    public GlowService(JavaPlugin plugin, WeaponRegistry weaponRegistry) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
            for (Player player : Bukkit.getOnlinePlayers()) {
                String weaponId = heldWeaponId(player);
                if (weaponId == null) {
                    player.setGlowing(false);
                    clearTeams(board, player);
                    continue;
                }
                String teamName = "exw_" + weaponId;
                Team team = board.getTeam(teamName);
                if (team == null) {
                    team = board.registerNewTeam(teamName);
                }
                team.prefix(Component.text("⚠ "));
                team.suffix(Component.text(" ⚠"));
                team.color(colors.getOrDefault(weaponId, NamedTextColor.WHITE));
                clearTeams(board, player);
                team.addEntry(player.getName());
                player.setGlowing(true);
            }
        }, 20L, 20L);
    }

    private String heldWeaponId(Player player) {
        WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
        return def == null ? null : def.id();
    }

    private void clearTeams(Scoreboard board, Player player) {
        for (Team team : board.getTeams()) {
            if (team.getName().startsWith("exw_")) {
                team.removeEntry(player.getName());
            }
        }
    }
}
