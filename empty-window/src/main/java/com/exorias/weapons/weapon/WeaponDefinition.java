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
                                "<italic><#c9a86a>⚠ Iron and ember — a king's mace in all but name.</#></italic>",
                                "<bold><gradient:#e07a2f:#ffde8a>Passive:</gradient></bold> <#ffe8c0>Mid-air hits deal extra damage.</#>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Air Dash</#>",
                                "<#fff2dc>Dash forward quickly in your movement direction, up to 12 blocks.</#>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Galactic Chain</#>",
                                "<#fff2dc>Enter a combo state where your 2nd hit deals AoE damage and your 3rd hit creates a gravity surge.</#>"
                        )),
                new WeaponDefinition("voidbreaker", Material.MACE, MM.deserialize("<bold><gradient:#5f4cff:#b67bff>Voidbreaker</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><#b8a8ff>⚠ Purple void edge — erupt, mark, punish.</#></italic>",
                                "<bold><gradient:#5f4cff:#b67bff>Passive:</gradient></bold> <#dcccff>Voidguard: projectiles hit for less damage.</#>",
                                "",
                                "<bold><gradient:#5f4cff:#b67bff>Ability:</gradient></bold> <#dcccff>Void Eruption</#>",
                                "<#ede6ff>Charge for 4 seconds then unleash a massive void explosion. Deals 18 damage, 250 shield damage, and launches enemies upward. Massive VFX.</#>",
                                "",
                                "<bold><gradient:#5f4cff:#b67bff>Ability:</gradient></bold> <#dcccff>Void Mark</#>",
                                "<#ede6ff>Marks all nearby enemies. Your next hit on each marked target deals bonus damage.</#>"
                        )),
                new WeaponDefinition("darkborn_spear", spear, MM.deserialize("<bold><gradient:#2e2e2e:#8f5cff>Darkborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><#9b7cff>⚠ Charcoal steel and violet haze.</#></italic>",
                                "<bold><gradient:#2e2e2e:#8f5cff>Passive:</gradient></bold> <#c4b0ff>Front-Strike: hits reward you with short Speed.</#>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>I See You...</#>",
                                "<#e8ddff>Your target sees "I see you..." on their screen, gets darkness, then is frozen in fear. You teleport in front of them and strike for 20 damage. Horror-themed assassin attack.</#>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>Void Zenith</#>",
                                "<#e8ddff>Pulls all nearby enemies toward you, then unleashes an expanding shockwave that pushes them back with darkness and slow falling.</#>"
                        )),
                new WeaponDefinition("lightborn_spear", spear, MM.deserialize("<bold><gradient:#fff58d:#ffcb47>Lightborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><#fff0b0>⚠ Bright gold kit — beam + guard.</#></italic>",
                                "<bold><gradient:#fff58d:#ffcb47>Passive:</gradient></bold> <#fff8dc>Light Marks: your hits apply Glow + Weakness.</#>",
                                "",
                                "<bold><gradient:#fff58d:#ffcb47>Ability:</gradient></bold> <#fff8dc>Gilded Comet</#>",
                                "<#fffef5>Unleash a wide golden beam that deals heavy damage to all enemies in its path.</#>",
                                "",
                                "<bold><gradient:#fff58d:#ffcb47>Ability:</gradient></bold> <#fff8dc>Aegis Bloom</#>",
                                "<#fffef5>Grants yourself absorption, regeneration and resistance. Your hits mark enemies with glow and weakness.</#>"
                        )),
                new WeaponDefinition("excalibur", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#8fd3ff:#ffffff>Excalibur</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><#bfe9ff>⚠ Ice-white steel — slow field + lightning finisher.</#></italic>",
                                "<bold><gradient:#8fd3ff:#ffffff>Passive:</gradient></bold> <#eaf8ff>Excalibur softens knockback while equipped.</#>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>King's Order</#>",
                                "<#ffffff>Create a sovereign holy field that slows and weakens all enemies within its radius.</#>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>Blade of Judgement</#>",
                                "<#ffffff>Every 4th hit strikes enemies with lightning and massive bonus damage.</#>"
                        )),
                new WeaponDefinition("poseidons_trident", Material.TRIDENT, MM.deserialize("<bold><gradient:#00d4ff:#0066ff>Poseidon's Trident</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.TRIDENT) + "</gray>",
                                "<italic><#4db8ff>⚠ Power of the seven seas, the god's wrath.</#></italic>",
                                "<bold><gradient:#00d4ff:#0066ff>Passive:</gradient></bold> <#b3e6ff>While in water or rain, you gain Speed and Dolphin's Grace.</#>",
                                "",
                                "<bold><gradient:#00d4ff:#0066ff>Ability:</gradient></bold> <#b3e6ff>Tidal Wave</#>",
                                "<#e6f7ff>Launch a powerful water wave that pushes enemies back, drenches them and deals damage.</#>",
                                "",
                                "<bold><gradient:#00d4ff:#0066ff>Ability:</gradient></bold> <#b3e6ff>Whirlpool</#>",
                                "<#e6f7ff>Creates a whirlpool that pulls enemies to its center, drowning them and dealing damage.</#>"
                        )),
                new WeaponDefinition("worldsplitter_axe", Material.NETHERITE_AXE, MM.deserialize("<bold><gradient:#6f6f6f:#111111>Worldsplitter Axe</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_AXE) + "</gray>",
                                "<italic><#b8b8b8>⚠ When it lands, the ground argues back.</#></italic>",
                                "<bold><gradient:#6f6f6f:#111111>Passive:</gradient></bold> <#d6d6d6>Low-health targets take extra damage.</#>",
                                "",
                                "<bold><gradient:#6f6f6f:#111111>Ability:</gradient></bold> <#d6d6d6>War Cry</#>",
                                "<#f0f0f0>Empower yourself with Strength II and Speed II for a short duration.</#>",
                                "",
                                "<bold><gradient:#6f6f6f:#111111>Ability:</gradient></bold> <#d6d6d6>Ruin's Edge</#>",
                                "<#f0f0f0>Empower your next 3 hits to deal significantly increased damage.</#>"
                        )),
                new WeaponDefinition("leviathans_blade", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#4cc6ff:#1f4fff>Leviathan's Blade</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><#8ad4ff>⚠ Deep blue water kit.</#></italic>",
                                "<bold><gradient:#4cc6ff:#1f4fff>Passive:</gradient></bold> <#ccefff>Deep Slow: your abyss magic applies crushing Slowness.</#>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Abyssal Skewer</#>",
                                "<#e6f7ff>Dash forward and unleash a splash AoE at the tip, dealing heavy damage and applying extreme slowness.</#>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Depth Collapse</#>",
                                "<#e6f7ff>Pulls all nearby enemies in, then releases a tidal wave that damages and slows all caught in it.</#>"
                        ))
        );
    }

    private static String matLine(Material m) {
        String raw = m.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        String[] parts = raw.split(" ");
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) continue;
            parts[i] = Character.toUpperCase(parts[i].charAt(0)) + parts[i].substring(1);
        }
        return String.join(" ", parts);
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
            case "poseidons_trident" -> "<gradient:#00d4ff:#0066ff>Poseidon's Trident</gradient>";
            case "worldsplitter_axe" -> "<gradient:#6f6f6f:#111111>Worldsplitter Axe</gradient>";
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
            case "poseidons_trident" -> "<gradient:#00d4ff:#0066ff>" + inner + "</gradient>";
            case "worldsplitter_axe" -> "<gradient:#6f6f6f:#111111>" + inner + "</gradient>";
            default -> "<white>" + inner + "</white>";
        };
    }
}
