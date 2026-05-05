package com.exorias.weapons.service;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class WeaponGuiService implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Component TITLE = MM.deserialize("<gradient:#6af7ff:#ff89f7>Exorias Weapons</gradient>");
    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;

    public WeaponGuiService(JavaPlugin plugin, WeaponRegistry weaponRegistry) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
    }

    public void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        ItemStack border = glass(Material.GRAY_STAINED_GLASS_PANE, "<dark_gray>✦</dark_gray>");
        for (int slot = 0; slot < 27; slot++) {
            if (slot <= 8 || slot >= 18 || slot == 9 || slot == 17) {
                inv.setItem(slot, border);
            }
        }
        int i = 10;
        for (String id : weaponRegistry.ids()) {
            WeaponDefinition def = weaponRegistry.byId(id).orElse(null);
            if (def == null) {
                continue;
            }
            inv.setItem(i++, def.createItem(weaponRegistry));
            if (i == 17) {
                i = 19;
            }
        }
        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!TITLE.equals(event.getView().title())) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        WeaponDefinition weapon = weaponRegistry.fromItem(clicked).orElse(null);
        if (weapon == null) {
            return;
        }
        player.getInventory().addItem(weapon.createItem(weaponRegistry));
        player.sendMessage(MM.deserialize("<dark_gray>[</dark_gray><gradient:#6af7ff:#ff89f7>Exorias</gradient><dark_gray>]</dark_gray> "
                + "<green>You received</green> " + WeaponDefinition.gradientName(weapon.id())));
        player.closeInventory();
    }

    private ItemStack glass(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(MM.deserialize(name));
        item.setItemMeta(meta);
        return item;
    }
}
