package com.exorias.weapons.listener;

import com.exorias.weapons.service.CooldownService;
import com.exorias.weapons.service.HudService;
import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import com.exorias.weapons.vfx.MathVfx;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class AbilityListener implements Listener {
    private record MarkState(UUID targetId, long expiresAt) {}

    private static final class VoidBombMark {
        final Set<UUID> targets = new HashSet<>();
        long expiresAt;
    }

    private static final double DAMAGE_SCALE = 0.5;

    private final JavaPlugin plugin;
    private final WeaponRegistry weaponRegistry;
    private final CooldownService cooldowns;
    private final HudService hud;
    private final Random random = new Random();

    private final Map<UUID, Integer> galacticChainHits = new HashMap<>();
    private final Map<UUID, Long> galacticChainWindow = new HashMap<>();
    private final Map<UUID, VoidBombMark> voidBombMarks = new HashMap<>();
    private final Map<UUID, Integer> excaliburCombo = new HashMap<>();
    private final Map<UUID, MarkState> lightbornMarks = new HashMap<>();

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
            VoidBombMark bomb = voidBombMarks.get(player.getUniqueId());
            long now = System.currentTimeMillis();
            if (bomb != null && bomb.expiresAt > now && bomb.targets.contains(target.getUniqueId())) {
                event.setDamage(event.getDamage() * 1.35);
                target.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, target.getLocation().add(0, 1, 0), 30, 0.5, 0.5, 0.5, 0.05);
                bomb.targets.remove(target.getUniqueId());
                if (bomb.targets.isEmpty()) {
                    voidBombMarks.remove(player.getUniqueId());
                }
            }
        }
        if ("excalibur".equals(weapon) && excaliburCombo.containsKey(player.getUniqueId())) {
            int hit = excaliburCombo.get(player.getUniqueId()) + 1;
            excaliburCombo.put(player.getUniqueId(), hit);
            if (hit < 4) {
                target.getWorld().spawnParticle(Particle.END_ROD, target.getLocation().add(0, 1, 0), 6, 0.25, 0.35, 0.25, 0.01);
            }
            if (hit >= 4) {
                Location strike = target.getLocation();
                World w = strike.getWorld();
                w.spawnParticle(Particle.FLASH, strike.clone().add(0, 1.2, 0), 3, 0.2, 0.4, 0.2, 0);
                w.spawnParticle(Particle.ELECTRIC_SPARK, strike.clone().add(0, 1.0, 0), 45, 0.8, 1.0, 0.8, 0.12);
                w.spawnParticle(Particle.END_ROD, strike.clone().add(0, 1, 0), 32, 0.55, 0.65, 0.55, 0.03);
                w.playSound(strike, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1f);
                w.strikeLightningEffect(strike.clone().add(0, 0, 0));
                w.strikeLightningEffect(strike.clone().add(0.4, 0, 0.3));
                w.strikeLightningEffect(strike.clone().add(-0.35, 0, -0.25));
                DamageSource lightning = DamageSource.builder(DamageType.LIGHTNING_BOLT)
                        .withCausingEntity(player)
                        .withDirectEntity(player)
                        .build();
                target.damage(scaled(4.0), lightning);
                target.setVelocity(player.getLocation().getDirection().normalize().multiply(0.85).setY(0.28));
                excaliburCombo.remove(player.getUniqueId());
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
            lightbornMarks.put(player.getUniqueId(), new MarkState(target.getUniqueId(), now + 30_000L));
            target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, true, true, true));
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true, true));
        }
    }

    private void castAbility1(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> warmaceAirDash(player);
            case "voidbreaker" -> voidPull(player);
            case "darkborn_spear" -> eclipseVortex(player);
            case "lightborn_spear" -> gildedComet(player);
            case "excalibur" -> kingsOrder(player);
            case "leviathans_blade" -> abyssalSkewer(player);
            default -> {
            }
        }
    }

    private void castAbility2(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> startGalacticChain(player);
            case "voidbreaker" -> voidMark(player);
            case "darkborn_spear" -> umbralCleave(player);
            case "lightborn_spear" -> aegisBloom(player);
            case "excalibur" -> bladeOfJudgement(player);
            case "leviathans_blade" -> depthCollapse(player);
            default -> {
            }
        }
    }

    private boolean startCd(Player p, String ability, long millis) {
        if (cooldowns.isOnCooldown(p.getUniqueId(), ability)) {
            return false;
        }
        cooldowns.setCooldown(p.getUniqueId(), ability, millis);
        return true;
    }

    /** Visual + action-bar ping when an ability actually fires. */
    private void abilityActivate(Player p, String pingMiniMessage, Color ringColor) {
        hud.pingAbility(p, pingMiniMessage);
        MathVfx.ringDust(p.getWorld(), p.getLocation().add(0, 0.12, 0), ringColor, 1f, 0.1, 1.45, 40);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.65f, 1.55f);
    }

    private void warmaceAirDash(Player p) {
        if (!startCd(p, "warmace:a1", 10_000L)) return;
        Vector dir = p.getEyeLocation().getDirection().normalize().multiply(1.8).setY(0.7);
        p.setVelocity(dir);
        p.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 1.25f);
        MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.CLOUD, 1.3, 2.4, 90);
        abilityActivate(p, WeaponDefinition.themedSpan("warmace", "« Air Dash »"), Color.fromRGB(224, 165, 95));
    }

    private void startGalacticChain(Player p) {
        if (!startCd(p, "warmace:a2", 22_000L)) return;
        galacticChainHits.put(p.getUniqueId(), 0);
        galacticChainWindow.put(p.getUniqueId(), System.currentTimeMillis() + 7000L);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.8f);
        abilityActivate(p, WeaponDefinition.themedSpan("warmace", "« Galactic Chain »"), Color.fromRGB(245, 190, 115));
    }

    private void handleGalacticChainHit(Player p, LivingEntity target, EntityDamageByEntityEvent event) {
        UUID id = p.getUniqueId();
        Long window = galacticChainWindow.get(id);
        if (window == null || window < System.currentTimeMillis()) {
            return;
        }
        int hit = galacticChainHits.getOrDefault(id, 0) + 1;
        galacticChainHits.put(id, hit);
        if (hit == 2) {
            aoeDamage(target.getLocation(), p, 4.5, 6.0);
            MathVfx.fibonacciSphere(target.getWorld(), target.getLocation().add(0, 1, 0), Particle.END_ROD, 1.8, 120);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.7f);
        } else if (hit >= 3) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 80, 250, false, false, true));
            target.setVelocity(new Vector(0, -1.35, 0));
            event.setDamage(event.getDamage() + scaled(2.0));
            MathVfx.doubleHelix(target.getWorld(), target.getLocation().add(0, 0.5, 0), Particle.CLOUD, 0.9, 1.8, 60);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9f, 1.4f);
            galacticChainHits.remove(id);
            galacticChainWindow.remove(id);
        }
    }

    private void voidPull(Player p) {
        LivingEntity target = nearestTarget(p, 8.0);
        if (target == null) return;
        if (!startCd(p, "voidbreaker:a1", 16_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("voidbreaker", "« Void Pull »"), Color.fromRGB(140, 110, 230));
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
                    damageShieldDurability(victim, 14);
                }
                MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.PORTAL, 1.2, 2.4, 88);
            }
        }.runTaskLater(plugin, 8L);
        p.playSound(p.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 0.65f, 0.85f);
        p.playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.55f, 0.55f);
    }

    private void damageShieldDurability(Player victim, int amount) {
        ItemStack off = victim.getInventory().getItemInOffHand();
        if (off.getType() != Material.SHIELD || !(off.getItemMeta() instanceof Damageable meta)) {
            return;
        }
        int dmg = meta.getDamage() + amount;
        int max = off.getType().getMaxDurability();
        meta.setDamage(Math.min(max, dmg));
        off.setItemMeta(meta);
    }

    private void voidMark(Player p) {
        VoidBombMark bomb = new VoidBombMark();
        bomb.expiresAt = System.currentTimeMillis() + 10_000L;
        for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 5, 5, 5)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                bomb.targets.add(le.getUniqueId());
                le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, true, true, true));
                le.getWorld().spawnParticle(Particle.SOUL, le.getLocation().add(0, 1, 0), 12, 0.35, 0.35, 0.35, 0.02);
            }
        }
        if (bomb.targets.isEmpty()) {
            return;
        }
        if (!startCd(p, "voidbreaker:a2", 20_000L)) return;
        voidBombMarks.put(p.getUniqueId(), bomb);
        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.7f, 1.8f);
        abilityActivate(p, WeaponDefinition.themedSpan("voidbreaker", "« Void Mark »"), Color.fromRGB(160, 115, 245));
    }

    private void eclipseVortex(Player p) {
        LivingEntity target = nearestTarget(p, 12.0);
        if (target == null) return;
        if (!startCd(p, "darkborn_spear:a1", 18_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Eclipse Vortex »"), Color.fromRGB(110, 75, 185));
        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, true, true, true));
        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.7f);
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!target.isValid() || !p.isValid()) {
                    return;
                }
                if (random.nextBoolean()) {
                    Location behind = target.getLocation().subtract(target.getLocation().getDirection().normalize().multiply(1.2));
                    p.teleport(behind);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 9, true, true, true));
                    MathVfx.fibonacciSphere(target.getWorld(), target.getLocation().add(0, 1, 0), Particle.SMOKE, 1.5, 95);
                } else {
                    aoeDamage(target.getLocation(), p, 8.0, 4.0);
                    target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 2, 0.3, 0.3, 0.3, 0.0);
                }
            }
        }.runTaskLater(plugin, 60L);
    }

    /** Frontal shadow slash — damage cone, not a beam. */
    private void umbralCleave(Player p) {
        if (!startCd(p, "darkborn_spear:a2", 60_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Umbral Cleave »"), Color.fromRGB(95, 65, 175));
        World w = p.getWorld();
        Location base = p.getLocation();
        Vector look = base.getDirection().setY(0).normalize();
        if (look.lengthSquared() < 0.01) {
            look = new Vector(0, 0, 1);
        }
        int hits = 0;
        for (LivingEntity le : w.getLivingEntities()) {
            if (le.getUniqueId().equals(p.getUniqueId()) || !le.isValid()) {
                continue;
            }
            Vector to = le.getLocation().toVector().subtract(base.toVector()).setY(0).normalize();
            double dist = base.distance(le.getLocation());
            if (dist > 6.5 || to.lengthSquared() < 0.01) {
                continue;
            }
            if (look.dot(to) < 0.42) {
                continue;
            }
            le.damage(scaled(5.5), p);
            le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 70, 0, true, true, true));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 45, 1, true, true, true));
            hits++;
        }
        Location arc = base.clone().add(look.clone().multiply(2.8)).add(0, 1.0, 0);
        MathVfx.ringDust(w, arc, Color.fromRGB(70, 30, 110), 1.1f, 0.05, 2.8, 44);
        MathVfx.ringDust(w, arc.clone().add(0, 0.25, 0), Color.fromRGB(140, 80, 200), 0.75f, 0.05, 2.2, 32);
        MathVfx.fibonacciSphere(w, arc, Particle.SOUL_FIRE_FLAME, 2.0, 55);
        w.spawnParticle(Particle.SWEEP_ATTACK, arc, 1, 0.4, 0.1, 0.4, 0);
        p.playSound(base, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 0.75f);
        p.playSound(base, Sound.ENTITY_WITHER_SHOOT, 0.45f, 1.2f);
        if (hits > 0) {
            cooldowns.setCooldown(p.getUniqueId(), "darkborn_spear:a2", 45_000L);
        } else {
            p.playSound(base, Sound.ENTITY_BREEZE_INHALE, 0.5f, 0.45f);
        }
    }

    private double resolveBeamBlockLength(Location eye, Vector dir, double max) {
        RayTraceResult blockHit = eye.getWorld().rayTraceBlocks(eye, dir, max, FluidCollisionMode.NEVER, true);
        if (blockHit != null && blockHit.getHitPosition() != null) {
            return Math.max(0.5, Math.min(max, eye.toVector().distance(blockHit.getHitPosition())));
        }
        if (blockHit != null && blockHit.getHitBlock() != null) {
            return Math.max(0.5, Math.min(max, eye.distance(blockHit.getHitBlock().getLocation().clone().add(0.5, 0.5, 0.5))));
        }
        double fallback = max;
        Vector d = dir.clone().normalize();
        for (double dist = 0.25; dist <= max; dist += 0.25) {
            Location pt = eye.clone().add(d.clone().multiply(dist));
            if (!pt.getBlock().isPassable()) {
                fallback = Math.max(0.5, dist - 0.25);
                break;
            }
        }
        return fallback;
    }

    /**
     * Reliable beam hit-test: ray vs entity {@link BoundingBox} (fixes missed hits on tall mobs / old dot test).
     */
    private LivingEntity traceBeamLiving(Player caster, Location eye, Vector dir, double maxDist) {
        Vector origin = eye.toVector();
        Vector d = dir.clone().normalize();
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity le : caster.getWorld().getLivingEntities()) {
            if (le.getUniqueId().equals(caster.getUniqueId()) || !le.isValid()) {
                continue;
            }
            BoundingBox box = le.getBoundingBox();
            RayTraceResult traceHit = box.rayTrace(origin, d, maxDist);
            if (traceHit == null || traceHit.getHitPosition() == null) {
                continue;
            }
            double dist = origin.distance(traceHit.getHitPosition());
            if (dist < bestDist) {
                bestDist = dist;
                best = le;
            }
        }
        return best;
    }

    private void gildedComet(Player p) {
        if (!startCd(p, "lightborn_spear:a1", 14_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("lightborn_spear", "« Gilded Comet »"), Color.fromRGB(255, 215, 115));
        Location eye = p.getEyeLocation();
        World world = p.getWorld();
        Vector dir = eye.getDirection().normalize();
        double len = Math.min(14.0, resolveBeamBlockLength(eye, dir, 14.0));
        len = Math.max(1.2, len);
        Location spin = eye.clone().subtract(dir.clone().multiply(0.15));
        for (int ring = 0; ring < 3; ring++) {
            double r = 0.45 + ring * 0.35;
            MathVfx.ringDust(world, spin, Color.fromRGB(255, 230, 140), 0.95f, -0.05 + ring * 0.12, r, 28 + ring * 6);
        }
        MathVfx.spiralBeamGold(world, eye, dir, len, 0.11, 0.38, 0.55);
        LivingEntity hit = traceBeamLiving(p, eye, dir, len);
        if (hit != null) {
            hit.damage(scaled(5.5), p);
            hit.setVelocity(dir.clone().multiply(0.55).setY(0.18));
            hit.getWorld().spawnParticle(Particle.END_ROD, hit.getLocation().add(0, 1, 0), 28, 0.45, 0.5, 0.45, 0.06);
            p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.55f, 1.35f);
        }
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 0.75f, 1.45f);
    }

    private void aegisBloom(Player p) {
        if (!startCd(p, "lightborn_spear:a2", 26_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("lightborn_spear", "« Aegis Bloom »"), Color.fromRGB(255, 225, 135));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 120, 0, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 1, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 0, true, true, true));
        Location c = p.getLocation().add(0, 1, 0);
        MathVfx.ringDust(p.getWorld(), c, Color.fromRGB(255, 240, 160), 1.15f, 0.1, 2.6, 52);
        MathVfx.ring(p.getWorld(), c, Particle.END_ROD, 2.6, 36);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.45f, 1.45f);
        p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.35f, 1.2f);
    }

    private void kingsOrder(Player p) {
        if (!startCd(p, "excalibur:a1", 35_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("excalibur", "« King's Order »"), Color.fromRGB(175, 225, 255));
        for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), 12, 12, 12)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 10, true, true, true));
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true, true));
            }
        }
        MathVfx.doubleHelix(p.getWorld(), p.getLocation(), Particle.END_ROD, 3.2, 3.4, 140);
        MathVfx.ring(p.getWorld(), p.getLocation().add(0, 0.15, 0), Particle.ENCHANT, 6.0, 64);
        MathVfx.ring(p.getWorld(), p.getLocation().add(0, 1.2, 0), Particle.CRIT, 4.5, 48);
        MathVfx.fibonacciSphere(p.getWorld(), p.getLocation().add(0, 1.4, 0), Particle.ENCHANT, 2.8, 70);
        for (int i = 0; i < 12; i++) {
            double a = (Math.PI * 2 * i) / 12.0;
            Location spark = p.getLocation().add(Math.cos(a) * 3.2, 0.2, Math.sin(a) * 3.2);
            p.getWorld().spawnParticle(Particle.END_ROD, spark, 2, 0.05, 0.2, 0.05, 0.01);
        }
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.35f, 1.8f);
    }

    private void bladeOfJudgement(Player p) {
        if (!startCd(p, "excalibur:a2", 24_000L)) return;
        excaliburCombo.put(p.getUniqueId(), 0);
        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.4f);
        abilityActivate(p, WeaponDefinition.themedSpan("excalibur", "« Blade of Judgement »"), Color.fromRGB(190, 235, 255));
        new BukkitRunnable() {
            @Override
            public void run() {
                excaliburCombo.remove(p.getUniqueId());
            }
        }.runTaskLater(plugin, 120L);
    }

    private void abyssalSkewer(Player p) {
        LivingEntity target = nearestTarget(p, 10.0);
        if (target == null) return;
        if (!startCd(p, "leviathans_blade:a1", 12_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("leviathans_blade", "« Abyssal Skewer »"), Color.fromRGB(70, 175, 255));
        Vector look = p.getEyeLocation().getDirection().normalize();
        p.setVelocity(look.clone().multiply(1.6).setY(0.35));
        new BukkitRunnable() {
            @Override
            public void run() {
                Location tip = p.getLocation().add(look.clone().multiply(3.2)).add(0, 0.7, 0);
                aoeDamage(tip, p, 3.2, 5.5);
                MathVfx.ring(p.getWorld(), tip, Particle.SPLASH, 2.4, 56);
                p.getWorld().spawnParticle(Particle.BUBBLE_POP, tip, 80, 1.2, 0.4, 1.2, 0.12);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.75f, 0.95f);
            }
        }.runTaskLater(plugin, 4L);
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 1.1f);
    }

    private void depthCollapse(Player p) {
        if (!startCd(p, "leviathans_blade:a2", 26_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("leviathans_blade", "« Depth Collapse »"), Color.fromRGB(55, 155, 245));
        World w = p.getWorld();
        Location base = p.getLocation();
        for (Entity e : w.getNearbyEntities(base, 8, 4, 8)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())) {
                Vector pull = base.toVector().subtract(le.getLocation().toVector()).normalize().multiply(0.42).setY(0.15);
                le.setVelocity(le.getVelocity().add(pull));
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, true, true, true));
            }
        }
        aoeDamage(base, p, 7.0, 3.2);
        Location fx = base.clone().add(0, 0.1, 0);
        MathVfx.ring(w, fx, Particle.SPLASH, 5.5, 72);
        w.spawnParticle(Particle.BUBBLE_COLUMN_UP, fx.clone().add(0, 0.15, 0), 120, 2.5, 0.3, 2.5, 0.08);
        p.playSound(base, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1f, 0.65f);
        p.playSound(base, Sound.ENTITY_GUARDIAN_ATTACK, 0.6f, 0.8f);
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
        voidBombMarks.entrySet().removeIf(e -> e.getValue().expiresAt < now || e.getValue().targets.isEmpty());
    }
}
