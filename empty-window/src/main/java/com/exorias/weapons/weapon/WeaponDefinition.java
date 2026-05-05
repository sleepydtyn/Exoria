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
        meta.lore(lore.stream().map(MM::deserialize).toList());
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
        String spearLine = matLine(spear);
        return List.of(
                new WeaponDefinition("warmace", Material.MACE, MM.deserialize("<bold><gradient:#e07a2f:#ffde8a>WarMace</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><#c9a86a>Iron and ember — a king’s mace in all but name.</#></italic>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Air Dash</#>",
                                "<#fff2dc>Forward hop. Uses your look direction.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ffe8c0><bold>10s</bold></#>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Galactic Chain</#>",
                                "<#fff2dc>Combo window: 2nd hit AoE, 3rd hit slam.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ffe8c0><bold>22s</bold></#>"
                        )),
                new WeaponDefinition("voidbreaker", Material.MACE, MM.deserialize("<bold><gradient:#5f4cff:#b67bff>Voidbreaker</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><#b8a8ff>Purple void edge — pull, mark, punish.</#></italic>",
                                "",
                                "<bold><gradient:#5f4cff:#b67bff>Ability:</gradient></bold> <#dcccff>Void Pull</#>",
                                "<#ede6ff>Tether yank + shove. Damages twice. Shields take durability chip while blocking.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#dcccff><bold>16s</bold></#>",
                                "",
                                "<bold><gradient:#5f4cff:#b67bff>Ability:</gradient></bold> <#dcccff>Void Mark</#>",
                                "<#ede6ff>Marks everyone in <bold>5</bold> blocks. Your next hit on each marked mob consumes the mark for bonus damage.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#dcccff><bold>20s</bold></#>"
                        )),
                new WeaponDefinition("darkborn_spear", spear, MM.deserialize("<bold><gradient:#2e2e2e:#8f5cff>Darkborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><#9b7cff>Charcoal steel and violet haze.</#></italic>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>Tyrant's Order</#>",
                                "<#e8ddff>Summon a <bold>15-block</bold> orbiting dark dominion. Targets in the zone are frozen for <bold>5s</bold> and afflicted with <bold>10s</bold> darkness; then you blink to a random trapped target.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#c4b0ff><bold>18s</bold></#>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>Void Zenith</#>",
                                "<#e8ddff>Rise <bold>5s</bold> as a void vortex orbits you and pulls foes in; at <bold>7s</bold> it detonates for damage + weakness. <bold>45s</bold> CD if the burst hits, else <bold>60s</bold>.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#c4b0ff><bold>60s</bold> <gray>/</gray> <bold>45s</bold></#>"
                        )),
                new WeaponDefinition("lightborn_spear", spear, MM.deserialize("<bold><gradient:#fff58d:#ffcb47>Lightborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><#fff0b0>Bright gold kit — beam + guard.</#></italic>",
                                "",
                                "<bold><gradient:#fff58d:#ffcb47>Ability:</gradient></bold> <#fff8dc>Gilded Comet</#>",
                                "<#fffef5>Spiral gold line down your crosshair; first thing in the path takes a hit.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#fff8dc><bold>14s</bold></#>",
                                "",
                                "<bold><gradient:#fff58d:#ffcb47>Ability:</gradient></bold> <#fff8dc>Aegis Bloom</#>",
                                "<#fffef5>Passive: hits apply a <bold>mark</bold> (glow + weakness). No extra burst on repeat hits.</#>",
                                "<#fffef5>Active: short absorption + regen + resistance.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#fff8dc><bold>26s</bold></#>"
                        )),
                new WeaponDefinition("excalibur", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#8fd3ff:#ffffff>Excalibur</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><#bfe9ff>Ice-white steel — slow field + lightning finisher.</#></italic>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>King's Order</#>",
                                "<#ffffff><bold>15-block</bold> sovereign field: slow + weakness across the zone with full interior and exterior holy effects.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#eaf8ff><bold>35s</bold></#>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>Blade of Judgement</#>",
                                "<#ffffff>Counts to <bold>4</bold> hits. Hit <bold>4</bold> is lightning damage + sparks + thunder + bolt flashes.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#eaf8ff><bold>24s</bold></#>"
                        )),
                new WeaponDefinition("leviathans_blade", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#4cc6ff:#1f4fff>Leviathan's Blade</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><#8ad4ff>Deep blue water kit.</#></italic>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Abyssal Skewer</#>",
                                "<#e6f7ff>Dash, then splash AoE at the tip.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ccefff><bold>12s</bold></#>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Depth Collapse</#>",
                                "<#e6f7ff>Pull-in tug on nearby mobs, then one wave AoE.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ccefff><bold>26s</bold></#>"
                        ))
        );
    }

    private static String matLine(Material m) {
        return m.name().replace('_', ' ').toUpperCase(Locale.ROOT);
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

    /** Same palette as the weapon name — use for HUD slots, pings, and themed snippets. */
    public static String themedSpan(String id, String inner) {
        return switch (normalize(id)) {
            case "warmace" -> "<gradient:#e07a2f:#ffde8a>" + inner + "</gradient>";
            case "voidbreaker" -> "<gradient:#5f4cff:#b67bff>" + inner + "</gradient>";
            case "darkborn_spear" -> "<gradient:#2e2e2e:#8f5cff>" + inner + "</gradient>";
            case "lightborn_spear" -> "<gradient:#fff58d:#ffcb47>" + inner + "</gradient>";
            case "excalibur" -> "<gradient:#8fd3ff:#ffffff>" + inner + "</gradient>";
            case "leviathans_blade" -> "<gradient:#4cc6ff:#1f4fff>" + inner + "</gradient>";
            default -> "<white>" + inner + "</white>";
        };
    }
}
