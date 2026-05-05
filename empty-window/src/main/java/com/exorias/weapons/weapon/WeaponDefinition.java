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
                                "<bold><gradient:#e07a2f:#ffde8a>Passive:</gradient></bold> <#ffe8c0>Mid-air hits deal extra damage.</#>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Air Dash</#>",
                                "<#fff2dc>Omnidirectional dash up to <bold>12 blocks</bold> (uses your movement direction).</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ffe8c0><bold>10s</bold></#>",
                                "",
                                "<bold><gradient:#e07a2f:#ffde8a>Ability:</gradient></bold> <#ffe8c0>Galactic Chain</#>",
                                "<#fff2dc>Combo window: 2nd hit AoE, 3rd hit gravity surge (heavy slowness + anti-jump feel).</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ffe8c0><bold>22s</bold></#>"
                        )),
                new WeaponDefinition("voidbreaker", Material.MACE, MM.deserialize("<bold><gradient:#5f4cff:#b67bff>Voidbreaker</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><#b8a8ff>Purple void edge — pull, mark, punish.</#></italic>",
                                "<bold><gradient:#5f4cff:#b67bff>Passive:</gradient></bold> <#dcccff>Voidguard: projectiles hit for less damage.</#>",
                                "",
                                "<bold><gradient:#5f4cff:#b67bff>Ability:</gradient></bold> <#dcccff>Void Pull</#>",
                                "<#ede6ff>Tethers the <bold>cursor target</bold> and drags them in. If they block with a shield, it takes <bold>200</bold> durability (ignores Unbreaking).</#>",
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
                                "<bold><gradient:#2e2e2e:#8f5cff>Passive:</gradient></bold> <#c4b0ff>Front-Strike: hits reward you with short Speed.</#>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>Tyrant's Order</#>",
                                "<#e8ddff>Summon a <bold>15-block</bold> orbiting dark dominion. Targets in the zone are frozen for <bold>5s</bold> and afflicted with <bold>10s</bold> darkness; then you blink to a random trapped target.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#c4b0ff><bold>18s</bold></#>",
                                "",
                                "<bold><gradient:#2e2e2e:#8f5cff>Ability:</gradient></bold> <#c4b0ff>Void Zenith</#>",
                                "<#e8ddff>Rise for <bold>5s</bold>. While you float, a black void circle expands (small -> large) and then vanishes. Anyone inside gets <bold>10s</bold> Darkness, Slowness <bold>III</bold>, and Weakness for <bold>7s</bold>.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#c4b0ff><bold>60s</bold> <gray>/</gray> <bold>45s</bold></#>"
                        )),
                new WeaponDefinition("lightborn_spear", spear, MM.deserialize("<bold><gradient:#fff58d:#ffcb47>Lightborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><#fff0b0>Bright gold kit — beam + guard.</#></italic>",
                                "<bold><gradient:#fff58d:#ffcb47>Passive:</gradient></bold> <#fff8dc>Light Marks: your hits apply Glow + Weakness.</#>",
                                "",
                                "<bold><gradient:#fff58d:#ffcb47>Ability:</gradient></bold> <#fff8dc>Gilded Comet</#>",
                                "<#fffef5>Hold <bold>3s</bold> to charge a wide golden beam (HUD shows <bold>charging....</bold>), then release.</#>",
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
                                "<bold><gradient:#8fd3ff:#ffffff>Passive:</gradient></bold> <#eaf8ff>Excalibur softens knockback while equipped.</#>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>King's Order</#>",
                                "<#ffffff><bold>15-block</bold> sovereign field: slow + weakness across the zone with full interior and exterior holy effects.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#eaf8ff><bold>35s</bold></#>",
                                "",
                                "<bold><gradient:#8fd3ff:#ffffff>Ability:</gradient></bold> <#eaf8ff>Blade of Judgement</#>",
                                "<#ffffff>Counts to <bold>4</bold> hits. On hit <bold>4</bold>, the bolt judges: if the victim is a player, lightning strikes them; otherwise it just deals <bold>5 hearts</bold>.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#eaf8ff><bold>24s</bold></#>"
                        )),
                new WeaponDefinition("poseidons_trident", Material.TRIDENT, MM.deserialize("<bold><gradient:#00d4ff:#0066ff>Poseidon's Trident</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.TRIDENT) + "</gray>",
                                "<italic><#4db8ff>Power of the seven seas, the god's wrath.</#></italic>",
                                "<bold><gradient:#00d4ff:#0066ff>Passive:</gradient></bold> <#b3e6ff>While in water or rain, you gain Speed and Dolphin's Grace.</#>",
                                "",
                                "<bold><gradient:#00d4ff:#0066ff>Ability:</gradient></bold> <#b3e6ff>Tidal Wave</#>",
                                "<#e6f7ff>Launch a powerful water wave that pushes enemies back and drenches them.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#b3e6ff><bold>12s</bold></#>",
                                "",
                                "<bold><gradient:#00d4ff:#0066ff>Ability:</gradient></bold> <#b3e6ff>Whirlpool</#>",
                                "<#e6f7ff>Creates a whirlpool that pulls enemies to its center and drowns them.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#b3e6ff><bold>22s</bold></#>"
                        )),
                new WeaponDefinition("worldsplitter_axe", Material.NETHERITE_AXE, MM.deserialize("<bold><gradient:#6f6f6f:#111111>Worldsplitter Axe</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_AXE) + "</gray>",
                                "<italic><#b8b8b8>When it lands, the ground argues back.</#></italic>",
                                "<bold><gradient:#6f6f6f:#111111>Passive:</gradient></bold> <#d6d6d6>Low-health targets take extra damage.</#>",
                                "",
                                "<bold><gradient:#6f6f6f:#111111>Ability:</gradient></bold> <#d6d6d6>Worldslice</#>",
                                "<#f0f0f0>Wide axe-slice along your cursor. Stronger vs injured foes.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#d6d6d6><bold>14s</bold></#>",
                                "",
                                "<bold><gradient:#6f6f6f:#111111>Ability:</gradient></bold> <#d6d6d6>Ruin’s Edge</#>",
                                "<#f0f0f0>Spin up a crackling ruin, then quake outward and apply weakness + slowness.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#d6d6d6><bold>26s</bold></#>"
                        )),
                new WeaponDefinition("leviathans_blade", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#4cc6ff:#1f4fff>Leviathan's Blade</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><#8ad4ff>Deep blue water kit.</#></italic>",
                                "<bold><gradient:#4cc6ff:#1f4fff>Passive:</gradient></bold> <#ccefff>Deep Slow: your abyss magic applies crushing Slowness.</#>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Abyssal Skewer</#>",
                                "<#e6f7ff>Dash, then splash AoE at the tip — targets take  Slowness <bold>X</bold> and boosted damage.</#>",
                                "<italic><gray>Sneak + LMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ccefff><bold>12s</bold></#>",
                                "",
                                "<bold><gradient:#4cc6ff:#1f4fff>Ability:</gradient></bold> <#ccefff>Depth Collapse</#>",
                                "<#e6f7ff>Pull foes in, then release a tidal wave. Slowness <bold>X</bold> plus stronger damage on the field.</#>",
                                "<italic><gray>Sneak + RMB</gray></italic>  <dark_gray>|</dark_gray>  <italic><gray>CD</gray></italic> <#ccefff><bold>26s</bold></#>"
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
