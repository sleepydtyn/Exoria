package com.exorias.weapons.weapon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;

public class WeaponDefinition {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final String id;
    private final Material material;
    private final Component displayName;
    private final List<String> lore;

    public WeaponDefinition(String id, Material material, Component displayName, List<String> lore) {
        this.id = id;
        this.material = material;
        this.displayName = displayName;
        this.lore = lore;
    }

    public String id() {
        return id;
    }

    public ItemStack createItem(WeaponRegistry registry) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(displayName);
        meta.lore(lore.stream().map(line -> MM.deserialize("<bold>" + line + "</bold>")).toList());
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(registry.weaponKey(), PersistentDataType.STRING, id);
        container.set(registry.markerKey(), PersistentDataType.BOOLEAN, true);
        stack.setItemMeta(meta);
        return stack;
    }

    public static List<WeaponDefinition> defaults() {
        Material spear = resolveSpearMaterial();
        return List.of(
                new WeaponDefinition("warmace", Material.MACE, MM.deserialize("<gradient:#e07a2f:#ffde8a>WarMace</gradient>"),
                        List.of(
                                "<gray>Forged in silence for a hidden king.</gray>",
                                "<gold>Sneak+LMB: Air Dash</gold>",
                                "<gray>Leap forward and keep pressure.</gray>",
                                "<light_purple>Sneak+RMB: Galactic Chain</light_purple>",
                                "<gray>Prime combo strikes for burst control.</gray>"
                        )),
                new WeaponDefinition("voidbreaker", Material.MACE, MM.deserialize("<gradient:#5f4cff:#b67bff>Voidbreaker</gradient>"),
                        List.of(
                                "<gray>A netherite mace that shatters wards and space alike.</gray>",
                                "<gold>Sneak+LMB: Void Pull</gold>",
                                "<gray>Yo-yo your target: drag in, then knock away.</gray>",
                                "<light_purple>Sneak+RMB: Void Mark</light_purple>",
                                "<gray>Your next hit on the marked target deals bonus damage.</gray>"
                        )),
                new WeaponDefinition("darkborn_spear", spear, MM.deserialize("<gradient:#2e2e2e:#8f5cff>Darkborn Spear</gradient>"),
                        List.of(
                                "<gray>Darkness made tangible.</gray>",
                                "<gold>Sneak+LMB: Eclipse Vortex</gold>",
                                "<gray>Blind and disorient your prey.</gray>",
                                "<light_purple>Sneak+RMB: Dark Spiral</light_purple>",
                                "<gray>Fire a piercing shadow beam.</gray>"
                        )),
                new WeaponDefinition("lightborn_spear", spear, MM.deserialize("<gradient:#fff58d:#ffcb47>Lightborn Spear</gradient>"),
                        List.of(
                                "<gray>Hope sharpened into a spear.</gray>",
                                "<gold>Sneak+LMB: Solar Burst</gold>",
                                "<gray>Radiant pulse around you.</gray>",
                                "<light_purple>Passive: Luminous Mark</light_purple>",
                                "<gray>First hit marks, next hit detonates and heals.</gray>"
                        )),
                new WeaponDefinition("excalibur", Material.NETHERITE_SWORD, MM.deserialize("<gradient:#8fd3ff:#ffffff>Excalibur</gradient>"),
                        List.of(
                                "<gray>Only the worthy command it.</gray>",
                                "<gold>Sneak+LMB: King's Order</gold>",
                                "<gray>Cripple nearby enemies briefly.</gray>",
                                "<light_purple>Sneak+RMB: Blade of Judgement</light_purple>",
                                "<gray>Empower a short combo finisher.</gray>"
                        )),
                new WeaponDefinition("leviathans_blade", Material.NETHERITE_SWORD, MM.deserialize("<gradient:#4cc6ff:#1f4fff>Leviathan's Blade</gradient>"),
                        List.of(
                                "<gray>An ocean king's verdict.</gray>",
                                "<gold>Sneak+LMB: Tidal Surge</gold>",
                                "<gray>Dash and knock enemies off rhythm.</gray>",
                                "<light_purple>Sneak+RMB: Ocean's Pressure</light_purple>",
                                "<gray>Apply stacks that burst after repeated hits.</gray>"
                        ))
        );
    }

    private static Material resolveSpearMaterial() {
        Material spear = Material.matchMaterial("NETHERITE_SPEAR");
        if (spear != null) {
            return spear;
        }
        Material spearFallback = Material.matchMaterial("SPEAR");
        if (spearFallback != null) {
            return spearFallback;
        }
        return Material.TRIDENT;
    }

    public static String normalize(String id) {
        return id.toLowerCase(Locale.ROOT).trim();
    }

    public static String gradientName(String id) {
        return switch (normalize(id)) {
            case "warmace" -> "<gradient:#e07a2f:#ffde8a>WarMace</gradient>";
            case "voidbreaker" -> "<gradient:#5f4cff:#b67bff>Voidbreaker</gradient>";
            case "darkborn_spear" -> "<gradient:#2e2e2e:#8f5cff>Darkborn Spear</gradient>";
            case "lightborn_spear" -> "<gradient:#fff58d:#ffcb47>Lightborn Spear</gradient>";
            case "excalibur" -> "<gradient:#8fd3ff:#ffffff>Excalibur</gradient>";
            case "leviathans_blade" -> "<gradient:#4cc6ff:#1f4fff>Leviathan's Blade</gradient>";
            default -> "<white>" + id + "</white>";
        };
    }
}
