package com.exorias.weapons.listener;

import com.exorias.weapons.service.CooldownService;
import com.exorias.weapons.service.HudService;
import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import com.exorias.weapons.vfx.MathVfx;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class AbilityListener implements Listener {
    private record MarkState(UUID targetId, long expiresAt) {}

    /** Applied to all custom-weapon melee hits and to every ability flat / AoE damage. */
    private static final double DAMAGE_SCALE = 0.5;

    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private final CooldownService cooldowns;
    private final HudService hud;
    private final Random random = new Random();

    private final Map<UUID, Integer> galacticChainHits = new HashMap<>();
    private final Map<UUID, Long> galacticChainWindow = new HashMap<>();
    private final Map<UUID, UUID> voidMarkTargets = new HashMap<>();
    private final Map<UUID, Integer> excaliburCombo = new HashMap<>();
    private final Map<UUID, Integer> oceanPressureStacks = new HashMap<>();
    private final Map<UUID, MarkState> lightbornMarks = new HashMap<>();
    private final Map<UUID, Long> leviathanArmor = new HashMap<>();

    public AbilityListener(JavaPlugin plugin, WeaponRegistry weaponRegistry, CooldownService cooldowns, HudService hud) {
        this.plugin = plugin;
        this.weaponRegistry = weaponRegistry;
        this.cooldowns = cooldowns;
        this.hud = hud;
        new BukkitRunnable() {
            @Override
            public void run() {
                cleanupExpired();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        boolean leftClick = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
        boolean rightClick = action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
        if (!leftClick && !rightClick) {
            return;
        }
        Player player = event.getPlayer();
        WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
        if (def == null) {
            return;
        }
        boolean triggered = false;
        String weapon = def.id();
        if (leftClick && player.isSneaking()) {
            castAbility1(player, weapon);
            triggered = true;
        } else if (rightClick && player.isSneaking()) {
            castAbility2(player, weapon);
            triggered = true;
        }
        // Only cancel input when an ability actually triggered.
        if (triggered) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
        if (def == null) {
            return;
        }
        String weapon = def.id();
        event.setDamage(event.getDamage() * DAMAGE_SCALE);
        if ("warmace".equals(weapon)) {
            handleGalacticChainHit(player, target, event);
            if (!player.isOnGround()) {
                event.setDamage(event.getDamage() * 1.12);
            }
        }
        if ("voidbreaker".equals(weapon)) {
            UUID marked = voidMarkTargets.get(player.getUniqueId());
            if (marked != null && marked.equals(target.getUniqueId())) {
                event.setDamage(event.getDamage() * 1.35);
                target.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, target.getLocation().add(0, 1, 0), 40, 0.6, 0.6, 0.6, 0.07);
                voidMarkTargets.remove(player.getUniqueId());
            }
        }
        if ("excalibur".equals(weapon) && excaliburCombo.containsKey(player.getUniqueId())) {
            int hit = excaliburCombo.get(player.getUniqueId()) + 1;
            excaliburCombo.put(player.getUniqueId(), hit);
            target.getWorld().strikeLightningEffect(target.getLocation());
            if (hit >= 4) {
                target.damage(scaled(9.0), player);
                target.setVelocity(player.getLocation().getDirection().normalize().multiply(1.4).setY(0.35));
                excaliburCombo.remove(player.getUniqueId());
            }
        }
        if ("leviathans_blade".equals(weapon) && oceanPressureStacks.containsKey(target.getUniqueId())) {
            int stacks = oceanPressureStacks.get(target.getUniqueId()) + 1;
            if (stacks >= 5) {
                target.damage(scaled(10.0), player);
                target.getWorld().spawnParticle(Particle.SPLASH, target.getLocation().add(0, 1, 0), 70, 1.2, 1.0, 1.2, 0.15);
                oceanPressureStacks.remove(target.getUniqueId());
                leviathanArmor.put(player.getUniqueId(), System.currentTimeMillis() + 6000L);
            } else {
                oceanPressureStacks.put(target.getUniqueId(), stacks);
            }
        }
        if ("darkborn_spear".equals(weapon)) {
            Vector targetDir = target.getLocation().getDirection().setY(0).normalize();
            Vector fromTarget = player.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0).normalize();
            if (targetDir.dot(fromTarget) > 0.35) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 50, 1, true, true, true));
            }
        }
        if ("lightborn_spear".equals(weapon)) {
            long now = System.currentTimeMillis();
            MarkState state = lightbornMarks.get(player.getUniqueId());
            if (state != null && state.expiresAt() > now && state.targetId().equals(target.getUniqueId())) {
                event.setDamage(event.getDamage() * 1.18);
                target.damage(scaled(3.0), player);
                player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + scaled(2.0)));
                MathVfx.lissajousBurst(target.getWorld(), target.getLocation(), Particle.END_ROD, 1.8, 120);
                lightbornMarks.remove(player.getUniqueId());
                hud.abilitySubtitle(player, "Luminous Mark", "Detonated on marked target.");
            } else {
                lightbornMarks.put(player.getUniqueId(), new MarkState(target.getUniqueId(), now + 12_000L));
                target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, true, true, true));
                hud.abilitySubtitle(player, "Luminous Mark", "Target marked for 12s.");
            }
        }
    }

    private void castAbility1(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> warmaceAirDash(player);
            case "voidbreaker" -> voidPull(player);
            case "darkborn_spear" -> eclipseVortex(player);
            case "lightborn_spear" -> solarBurst(player);
            case "excalibur" -> kingsOrder(player);
            case "leviathans_blade" -> tidalSurge(player);
            default -> {
            }
        }
    }

    private void castAbility2(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> startGalacticChain(player);
            case "voidbreaker" -> voidMark(player);
            case "darkborn_spear" -> darkSpiral(player);
            case "lightborn_spear" -> hud.abilitySubtitle(player, "Luminous Mark", "Passive marks your next hit target.");
            case "excalibur" -> bladeOfJudgement(player);
            case "leviathans_blade" -> oceansPressure(player);
            default -> {
            }
        }
    }

    private boolean startCd(Player p, String ability, long millis, String name) {
        String key = ability;
        if (cooldowns.isOnCooldown(p.getUniqueId(), key)) {
            hud.abilitySubtitle(p, "Cooldown", name + " " + String.format("%.1fs", cooldowns.millisLeft(p.getUniqueId(), key) / 1000.0));
            return false;
        }
        cooldowns.setCooldown(p.getUniqueId(), key, millis);
        return true;
    }

    private void warmaceAirDash(Player p) {
        if (!startCd(p, "warmace:a1", 10_000L, "Air Dash")) return;
        Vector dir = p.getEyeLocation().getDirection().normalize().multiply(1.8).setY(0.7);
        p.setVelocity(dir);
        p.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 1.25f);
        MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.CLOUD, 1.3, 2.4, 90);
        hud.abilitySubtitle(p, "Air Dash", "A sky-hop that breaks momentum limits.");
    }

    private void startGalacticChain(Player p) {
        if (!startCd(p, "warmace:a2", 22_000L, "Galactic Chain")) return;
        galacticChainHits.put(p.getUniqueId(), 0);
        galacticChainWindow.put(p.getUniqueId(), System.currentTimeMillis() + 7000L);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.8f);
        hud.abilitySubtitle(p, "Galactic Chain", "Constellations bend to your combo.");
    }

    private void handleGalacticChainHit(Player p, LivingEntity target, EntityDamageByEntityEvent event) {
        UUID id = p.getUniqueId();
        Long window = galacticChainWindow.get(id);
        if (window == null || window < System.currentTimeMillis()) {
            return;
        }
        int hit = galacticChainHits.getOrDefault(id, 0) + 1;
        galacticChainHits.put(id, hit);
        if (hit == 1) {
            hud.abilitySubtitle(p, "Galactic Chain", "Second hit window opened");
        } else if (hit == 2) {
            aoeDamage(target.getLocation(), p, 4.5, 6.0);
            MathVfx.fibonacciSphere(target.getWorld(), target.getLocation().add(0, 1, 0), Particle.END_ROD, 1.8, 120);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.7f);
        } else if (hit >= 3) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 80, 250, false, false, true));
            target.setVelocity(new Vector(0, -1.35, 0));
            event.setDamage(event.getDamage() + scaled(2.0));
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9f, 1.4f);
            galacticChainHits.remove(id);
            galacticChainWindow.remove(id);
        }
    }

    private void voidPull(Player p) {
        if (!startCd(p, "voidbreaker:a1", 16_000L, "Void Pull")) return;
        LivingEntity target = nearestTarget(p, 8.0);
        if (target == null) return;
        MathVfx.beamBetween(p.getWorld(), p.getEyeLocation(), target.getEyeLocation(), Color.fromRGB(88, 44, 150), 0.85f, 0.18);
        Vector toCaster = p.getLocation().toVector().subtract(target.getLocation().toVector()).normalize().multiply(1.25).setY(0.2);
        target.setVelocity(toCaster);
        target.damage(scaled(5.0), p);
        new BukkitRunnable() {
            @Override
            public void run() {
                Vector away = target.getLocation().toVector().subtract(p.getLocation().toVector()).normalize().multiply(1.5).setY(0.32);
                target.setVelocity(away);
                target.damage(scaled(5.0), p);
                if (target instanceof Player victim && victim.isBlocking()) {
                    victim.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60, 1, true, true, true));
                }
                MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.PORTAL, 1.2, 2.4, 88);
            }
        }.runTaskLater(plugin, 8L);
        p.playSound(p.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 0.65f, 0.85f);
        p.playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.55f, 0.55f);
        hud.abilitySubtitle(p, "Void Pull", "Your gravity crushes and rejects.");
    }

    private void voidMark(Player p) {
        if (!startCd(p, "voidbreaker:a2", 20_000L, "Void Mark")) return;
        LivingEntity target = nearestTarget(p, 8.0);
        if (target == null) {
            hud.abilitySubtitle(p, "Void Mark", "No target in range.");
            return;
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0, true, true, true));
        voidMarkTargets.put(p.getUniqueId(), target.getUniqueId());
        target.getWorld().spawnParticle(Particle.WITCH, target.getLocation().add(0, 1, 0), 25, 0.4, 0.4, 0.4, 0.0);
        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.7f, 1.8f);
        hud.abilitySubtitle(p, "Void Mark", "Next hit on marked target deals bonus damage.");
    }

    private void eclipseVortex(Player p) {
        if (!startCd(p, "darkborn_spear:a1", 18_000L, "Eclipse Vortex")) return;
        LivingEntity target = nearestTarget(p, 12.0);
        if (target == null) return;
        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 1, true, true, true));
        new BukkitRunnable() {
            @Override
            public void run() {
                if (random.nextBoolean()) {
                    Location behind = target.getLocation().subtract(target.getLocation().getDirection().normalize().multiply(1.2));
                    p.teleport(behind);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 10, true, true, true));
                    MathVfx.fibonacciSphere(target.getWorld(), target.getLocation().add(0, 1, 0), Particle.SMOKE, 1.5, 95);
                } else {
                    aoeDamage(target.getLocation(), p, 8.0, 6.0);
                    target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 2, 0.3, 0.3, 0.3, 0.0);
                }
            }
        }.runTaskLater(plugin, 60L);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.7f);
        hud.abilitySubtitle(p, "Eclipse Vortex", "The dark is my domain, that means that i will always win in the darkness.");
    }

    private void darkSpiral(Player p) {
        if (!startCd(p, "darkborn_spear:a2", 60_000L, "Dark Spiral")) return;
        Location eye = p.getEyeLocation();
        World world = p.getWorld();
        Vector dir = eye.getDirection().normalize();
        RayTraceResult blockHit = world.rayTraceBlocks(eye, dir, 18.0, FluidCollisionMode.NEVER, true);
        double maxLen = 18.0;
        if (blockHit != null) {
            if (blockHit.getHitPosition() != null) {
                maxLen = Math.min(18.0, eye.toVector().distance(blockHit.getHitPosition()));
            } else if (blockHit.getHitBlock() != null) {
                maxLen = Math.min(18.0, eye.distance(blockHit.getHitBlock().getLocation().clone().add(0.5, 0.5, 0.5)));
            }
        }
        MathVfx.beamVoid(world, eye, dir, maxLen, 0.11);
        LivingEntity hit = null;
        for (double d = 0.35; d <= maxLen; d += 0.32) {
            Location point = eye.clone().add(dir.clone().multiply(d));
            for (Entity e : world.getNearbyEntities(point, 0.65, 0.65, 0.65)) {
                if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                    hit = le;
                    break;
                }
            }
            if (hit != null) break;
        }
        if (hit != null) {
            hit.damage(scaled(13.0), p);
            hit.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, true, true, true));
            hit.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true, true));
            MathVfx.fibonacciSphere(world, hit.getLocation().add(0, 1.0, 0), Particle.DRAGON_BREATH, 1.4, 55);
            cooldowns.setCooldown(p.getUniqueId(), "darkborn_spear:a2", 45_000L);
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.6f);
            hud.abilitySubtitle(p, "Dark Spiral", "Darkness collapses into a lethal beam.");
        } else {
            hud.abilitySubtitle(p, "Dark Spiral", "Missed shot - overheat cooldown triggered.");
        }
    }

    private void solarBurst(Player p) {
        if (!startCd(p, "lightborn_spear:a1", 14_000L, "Solar Burst")) return;
        MathVfx.lissajousBurst(p.getWorld(), p.getLocation(), Particle.FLAME, 2.0, 130);
        aoeDamage(p.getLocation(), p, 4.8, 6.0);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.55f, 1.2f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.35f, 1.85f);
        hud.abilitySubtitle(p, "Solar Burst", "Light converges then erupts outward.");
    }

    private void kingsOrder(Player p) {
        if (!startCd(p, "excalibur:a1", 35_000L, "King's Order")) return;
        for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 12, 12, 12)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 10, true, true, true));
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true, true));
            }
        }
        MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.END_ROD, 3.2, 3.4, 140);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        hud.abilitySubtitle(p, "King's Order", "All kneel before the rightful king.");
    }

    private void bladeOfJudgement(Player p) {
        if (!startCd(p, "excalibur:a2", 24_000L, "Blade of Judgement")) return;
        excaliburCombo.put(p.getUniqueId(), 0);
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 1.6f);
        hud.abilitySubtitle(p, "Blade of Judgement", "Four cuts decide their fate.");
        new BukkitRunnable() {
            @Override
            public void run() {
                excaliburCombo.remove(p.getUniqueId());
            }
        }.runTaskLater(plugin, 120L);
    }

    private void tidalSurge(Player p) {
        if (!startCd(p, "leviathans_blade:a1", 12_000L, "Tidal Surge")) return;
        LivingEntity target = nearestTarget(p, 10.0);
        if (target == null) return;
        Vector toTarget = target.getLocation().toVector().subtract(p.getLocation().toVector()).normalize().multiply(1.55).setY(0.25);
        p.setVelocity(toTarget);
        new BukkitRunnable() {
            @Override
            public void run() {
                target.damage(scaled(7.0), p);
                target.setVelocity(toTarget.clone().normalize().multiply(1.35).setY(0.32));
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 80, 0, true, true, true));
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1, true, true, true));
                MathVfx.ring(target.getWorld(), target.getLocation(), Particle.SPLASH, 2.3, 70);
            }
        }.runTaskLater(plugin, 5L);
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 1.1f);
        hud.abilitySubtitle(p, "Tidal Surge", "A crushing wave drives your charge.");
    }

    private void oceansPressure(Player p) {
        if (!startCd(p, "leviathans_blade:a2", 28_000L, "Ocean's Pressure")) return;
        for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 10, 10, 10)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 140, 0, true, true, true));
                oceanPressureStacks.put(le.getUniqueId(), 0);
            }
        }
        p.getWorld().spawnParticle(Particle.BUBBLE_POP, p.getLocation().add(0, 1, 0), 90, 2.6, 1.4, 2.6, 0.2);
        p.playSound(p.getLocation(), Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1f, 0.7f);
        hud.abilitySubtitle(p, "Ocean's Pressure", "Marked prey drowns in five strikes.");
    }

    private void aoeDamage(Location center, Player owner, double radius, double damage) {
        double d = scaled(damage);
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(owner.getUniqueId())) {
                le.damage(d, owner);
            }
        }
    }

    private static double scaled(double damage) {
        return damage * DAMAGE_SCALE;
    }

    private LivingEntity nearestTarget(Player player, double radius) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity e : player.getWorld().getNearbyEntities(player.getLocation(), radius, radius, radius)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(player.getUniqueId())) {
                double d = le.getLocation().distanceSquared(player.getLocation());
                if (d < best) {
                    best = d;
                    nearest = le;
                }
            }
        }
        return nearest;
    }

    @EventHandler
    public void onDefensivePassives(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        String held = heldWeapon(player);
        if (held == null) {
            return;
        }
        if ("voidbreaker".equals(held) && event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
            event.setDamage(event.getDamage() * 0.65);
        }
        if ("leviathans_blade".equals(held) && leviathanArmor.getOrDefault(player.getUniqueId(), 0L) > System.currentTimeMillis()) {
            event.setDamage(event.getDamage() * 0.75);
        }
    }

    @EventHandler
    public void onKnockback(PlayerVelocityEvent event) {
        Player player = event.getPlayer();
        String held = heldWeapon(player);
        if ("excalibur".equals(held)) {
            event.setVelocity(event.getVelocity().multiply(0.8));
        }
    }

    private String heldWeapon(Player player) {
        WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
        return def == null ? null : def.id();
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        lightbornMarks.entrySet().removeIf(e -> e.getValue().expiresAt() < now);
        leviathanArmor.entrySet().removeIf(e -> e.getValue() < now);
    }
}
