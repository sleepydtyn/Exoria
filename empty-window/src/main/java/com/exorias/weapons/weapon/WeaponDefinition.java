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
                new WeaponDefinition("warmace", Material.MACE, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>WarMace</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><gray>A weapon forged by slaves in secret for a king they will never know.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Air Dash</#>",
                                "<white>A hop-like burst that helps you <bold>cross gaps</bold> and stay airborne.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>10s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Galactic Chain</#>",
                                "<white><bold>Ctrl + RMB</bold> primes a combo window. Hit <bold>1</bold> → timer for hit <bold>2</bold> (AoE). Hit <bold>3</bold> slams gravity and locks jumps briefly.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>22s</bold></white>"
                        )),
                new WeaponDefinition("voidbreaker", Material.MACE, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>Voidbreaker</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.MACE) + "</gray>",
                                "<italic><gray>A weapon forged for destruction; its full potential may never be known.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Void Pull</#>",
                                "<white>Pulls a foe in, then shoves them away for <bold>two</bold> scaled hits. Blocking with a <bold>shield</bold> drains its durability.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>16s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Void Mark</#>",
                                "<white>Everyone within <bold>5</bold> blocks is marked for <bold>10s</bold>. Your next hit on a marked foe deals <bold>bonus</bold> damage (one consume per target).</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>20s</bold></white>"
                        )),
                new WeaponDefinition("darkborn_spear", spear, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>Darkborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><gray>A spear forged in darkness, never meant to see daylight.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Eclipse Vortex</#>",
                                "<white>Applies <bold>Darkness</bold>. After <bold>3s</bold>, <bold>50%</bold> teleport behind for a <bold>2s</bold> heavy slow; else an <bold>8</bold>-block vortex hits everyone except you.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>18s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Dark Spiral</#>",
                                "<white>Fires a true void <bold>beam</bold>. On hit: <bold>Darkness</bold> + <bold>Weakness</bold> (<bold>5s</bold> each). Miss: full <bold>60s</bold> cooldown; hit: <bold>45s</bold>.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>60s</bold> <gray>(</gray><bold>45s</bold> <gray>if beam hits)</gray></white>"
                        )),
                new WeaponDefinition("lightborn_spear", spear, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>Lightborn Spear</gradient></bold>"),
                        List.of(
                                "<gray>" + spearLine + "</gray>",
                                "<italic><gray>Forged for hope — in the wrong hands, it still devastates.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Solar Burst</#>",
                                "<white>Charges light in <bold>rings</bold>, then detonates around you for AoE damage.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>14s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Solar Flare</#>",
                                "<white><bold>Passive:</bold> first hit <bold>marks</bold> for <bold>30s</bold> + brief <bold>Weakness</bold>; a second hit on the same target <bold>bursts</bold> for modest bonus damage + heal.</white>",
                                "<white>Active: a quick <bold>flare ring</bold> for light peel damage (<bold>30s</bold> CD).</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>30s</bold> <gray>(active only)</gray></white>"
                        )),
                new WeaponDefinition("excalibur", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>Excalibur</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><gray>Only the worthy may command its radiance.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>King's Order</#>",
                                "<white>Heavy <bold>slow</bold> + <bold>weakness</bold> aura with layered <bold>VFX</bold> in a wide radius.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>35s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Blade of Judgement</#>",
                                "<white>Primes <bold>4</bold> strikes. The <bold>4th</bold> hit deals one clean burst — <bold>no</bold> lightning spam — only a single strike flash.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>24s</bold></white>"
                        )),
                new WeaponDefinition("leviathans_blade", Material.NETHERITE_SWORD, MM.deserialize("<bold><gradient:#ff5eed:#ff99ee>Leviathan's Blade</gradient></bold>"),
                        List.of(
                                "<gray>" + matLine(Material.NETHERITE_SWORD) + "</gray>",
                                "<italic><gray>An ocean king's verdict, written in salt and steel.</gray></italic>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Tidal Surge</#>",
                                "<white>Dash to pressure a target with water knockback and slows.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + LMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>12s</bold></white>",
                                "",
                                "<bold><#ff66ee>Ability:</#></bold> <#f5a8ff>Ocean's Pressure</#>",
                                "<white>Marks foes with stacks; at <bold>5</bold> stacks detonation is now a <bold>small</bold> AoE + slow — <bold>not</bold> a one-tap burst.</white>",
                                "<italic><gray>Activation:</gray></italic> <white>Sneak + RMB</white> <dark_gray>|</dark_gray> <italic><gray>Cooldown:</gray></italic> <white><bold>28s</bold></white>"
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
}
