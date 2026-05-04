package com.exorias.weapons.command;

import com.exorias.weapons.service.WeaponGuiService;
import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExoriasWeaponsCommand implements CommandExecutor, TabCompleter {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final WeaponRegistry weaponRegistry;
    private final WeaponGuiService guiService;

    public ExoriasWeaponsCommand(WeaponRegistry weaponRegistry, WeaponGuiService guiService) {
        this.weaponRegistry = weaponRegistry;
        this.guiService = guiService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(MM.deserialize("<dark_gray>[</dark_gray><gradient:#6af7ff:#ff89f7>Exorias</gradient><dark_gray>]</dark_gray> "
                    + "<yellow>Usage:</yellow> /" + label + " <gui|list|give> ..."));
            return true;
        }

        if (args[0].equalsIgnoreCase("list")) {
            String pretty = weaponRegistry.ids().stream().map(WeaponDefinition::gradientName).reduce((a, b) -> a + "<gray>, </gray>" + b).orElse("<gray>none</gray>");
            sender.sendMessage(MM.deserialize("<dark_gray>[</dark_gray><gradient:#6af7ff:#ff89f7>Exorias</gradient><dark_gray>]</dark_gray> " + pretty));
            return true;
        }
        if (args[0].equalsIgnoreCase("gui")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(MM.deserialize("<red>Only players can open the GUI.</red>"));
                return true;
            }
            guiService.open(player);
            return true;
        }

        if (args.length < 2 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage(MM.deserialize("<dark_gray>[</dark_gray><gradient:#6af7ff:#ff89f7>Exorias</gradient><dark_gray>]</dark_gray> "
                    + "<yellow>Usage:</yellow> /" + label + " <gui|list|give> ..."));
            return true;
        }

        String weaponId = args[1].toLowerCase(Locale.ROOT);
        WeaponDefinition weapon = weaponRegistry.byId(weaponId).orElse(null);
        if (weapon == null) {
            sender.sendMessage(MM.deserialize("<red>Unknown weapon:</red> <gray>" + weaponId + "</gray>"));
            return true;
        }

        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                sender.sendMessage(MM.deserialize("<red>Player not found:</red> <gray>" + args[2] + "</gray>"));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(MM.deserialize("<red>Console must provide a player.</red>"));
            return true;
        }

        target.getInventory().addItem(weapon.createItem(weaponRegistry));
        sender.sendMessage(MM.deserialize("<dark_gray>[</dark_gray><gradient:#6af7ff:#ff89f7>Exorias</gradient><dark_gray>]</dark_gray> "
                + "<green>Gave</green> " + WeaponDefinition.gradientName(weapon.id()) + " <green>to</green> <white>" + target.getName() + "</white>"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (args.length == 1) {
            List<String> first = List.of("give", "list", "gui");
            String start = args[0].toLowerCase(Locale.ROOT);
            first.stream().filter(it -> it.startsWith(start)).forEach(suggestions::add);
        } else if (args.length == 2 && "give".equalsIgnoreCase(args[0])) {
            String start = args[1].toLowerCase(Locale.ROOT);
            weaponRegistry.ids().stream().filter(it -> it.startsWith(start)).forEach(suggestions::add);
        } else if (args.length == 3 && "give".equalsIgnoreCase(args[0])) {
            String start = args[2].toLowerCase(Locale.ROOT);
            Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(start)).forEach(suggestions::add);
        }
        return suggestions;
    }
}
