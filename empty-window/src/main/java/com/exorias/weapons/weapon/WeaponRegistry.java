package com.exorias.weapons.weapon;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class WeaponRegistry {
    private final Map<String, WeaponDefinition> byId = new HashMap<>();
    private final NamespacedKey weaponKey;
    private final NamespacedKey markerKey;

    public WeaponRegistry(JavaPlugin plugin) {
        this.weaponKey = new NamespacedKey(plugin, "weapon_id");
        this.markerKey = new NamespacedKey(plugin, "custom_weapon_marker");
    }

    public void registerDefaults() {
        WeaponDefinition.defaults().forEach(this::register);
    }

    public void register(WeaponDefinition weapon) {
        byId.put(WeaponDefinition.normalize(weapon.id()), weapon);
    }

    public Optional<WeaponDefinition> byId(String id) {
        return Optional.ofNullable(byId.get(WeaponDefinition.normalize(id)));
    }

    public List<String> ids() {
        return byId.keySet().stream().sorted().toList();
    }

    public Optional<WeaponDefinition> fromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer container = meta.getPersistentDataContainer();
        Boolean marker = container.get(markerKey, PersistentDataType.BOOLEAN);
        if (marker == null || !marker) {
            return Optional.empty();
        }

        String id = container.get(weaponKey, PersistentDataType.STRING);
        if (id == null) {
            return Optional.empty();
        }
        return byId(id);
    }

    public NamespacedKey weaponKey() {
        return weaponKey;
    }

    public NamespacedKey markerKey() {
        return markerKey;
    }
}
