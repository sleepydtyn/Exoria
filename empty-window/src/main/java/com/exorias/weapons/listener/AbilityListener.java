package com.exorias.weapons.listener;

import com.exorias.weapons.service.CooldownService;
import com.exorias.weapons.service.HudService;
import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import com.exorias.weapons.vfx.MathVfx;
import org.bukkit.Bukkit;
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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

    private static final class KingsOrderField {
        final UUID owner;
        final Location center;
        final long expiresAt;
        final BukkitTask task;

        KingsOrderField(UUID owner, Location center, long expiresAt, BukkitTask task) {
            this.owner = owner;
            this.center = center;
            this.expiresAt = expiresAt;
            this.task = task;
        }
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
    /** Darkborn spear A2 channel — prevents stacking casts. */
    private final Set<UUID> darkbornAscentActive = new HashSet<>();
    private final Map<UUID, BukkitTask> darkbornAscentTasks = new HashMap<>();
    private final Map<UUID, KingsOrderField> kingsOrderFields = new HashMap<>();
    private final Map<UUID, Integer> worldsplitterEmpowered = new HashMap<>();
    private final Set<UUID> dashingPlayers = new HashSet<>();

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
                boolean victimIsPlayer = target instanceof Player;
                if (victimIsPlayer) {
                    // Make the 4th hit feel like a “judgement” bolt landing on the victim.
                    w.strikeLightningEffect(strike.clone());
                    w.strikeLightningEffect(strike.clone().add(0.4, 0, 0.3));
                    w.strikeLightningEffect(strike.clone().add(-0.35, 0, -0.25));
                }
                DamageSource lightning = DamageSource.builder(DamageType.LIGHTNING_BOLT)
                        .withCausingEntity(player)
                        .withDirectEntity(player)
                        .build();
                // Lock damage to “5 hearts” from the ability finisher.
                event.setDamage(0.0);
                target.damage(10.0, lightning);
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
        if ("worldsplitter_axe".equals(weapon)) {
            Integer empowered = worldsplitterEmpowered.get(player.getUniqueId());
            if (empowered != null && empowered > 0) {
                event.setDamage(event.getDamage() * 2.5);
                target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0), 15, 0.4, 0.4, 0.4, 0.1);
                empowered--;
                if (empowered > 0) {
                    worldsplitterEmpowered.put(player.getUniqueId(), empowered);
                } else {
                    worldsplitterEmpowered.remove(player.getUniqueId());
                }
            }
        }
    }

    private void castAbility1(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> warmaceAirDash(player);
            case "voidbreaker" -> voidEruption(player);
            case "darkborn_spear" -> iSeeYou(player);
            case "lightborn_spear" -> gildedComet(player);
            case "excalibur" -> kingsOrder(player);
            case "leviathans_blade" -> abyssalSkewer(player);
            case "poseidons_trident" -> tidalWave(player);
            case "worldsplitter_axe" -> worldSlice(player);
            default -> {
            }
        }
    }

    private void castAbility2(Player player, String weapon) {
        switch (weapon) {
            case "warmace" -> startGalacticChain(player);
            case "voidbreaker" -> voidMark(player);
            case "darkborn_spear" -> voidZenith(player);
            case "lightborn_spear" -> aegisBloom(player);
            case "excalibur" -> bladeOfJudgement(player);
            case "leviathans_blade" -> depthCollapse(player);
            case "poseidons_trident" -> whirlpool(player);
            case "worldsplitter_axe" -> ruinEdge(player);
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
        // Keep the “ping” light to avoid particle spam during heavy fights.
        MathVfx.ringDust(p.getWorld(), p.getLocation().add(0, 0.12, 0), ringColor, 1f, 0.1, 1.45, 24);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.65f, 1.55f);
    }

    private void warmaceAirDash(Player p) {
        if (!startCd(p, "warmace:a1", 10_000L)) return;
        if (dashingPlayers.contains(p.getUniqueId())) return;

        World w = p.getWorld();
        Vector look = p.getEyeLocation().getDirection().clone();
        look.setY(0);
        Vector move = p.getVelocity().clone();
        move.setY(0);
        Vector dir = (move.lengthSquared() > 0.01) ? move.normalize() : look.normalize();
        if (dir.lengthSquared() < 1e-6) {
            dir = new Vector(0, 0, 1);
        }

        double dashMax = 12.0;
        Location eye = p.getEyeLocation();
        double dashLen = resolveBeamBlockLength(eye, dir, dashMax);
        Location start = p.getLocation().clone();

        // Mark player as dashing
        dashingPlayers.add(p.getUniqueId());

        // Omni-directional dash VFX at start
        Color ember = Color.fromRGB(235, 125, 50);
        MathVfx.beamBetween(w, start.clone().add(0, 1.0, 0), start.clone().add(dir.clone().multiply(dashLen)).add(0, 1.0, 0), ember, 1.0f, 0.25);
        MathVfx.ringDust(w, start.clone().add(0, 0.1, 0), ember, 1.35f, 0.05, 1.5, 90);

        // Apply dash velocity - strong impulse for smooth dash
        p.setFallDistance(0f);
        Vector dashVelocity = dir.clone().multiply(2.8).setY(0.15);
        p.setVelocity(dashVelocity);

        p.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 1.35f);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 0.85f);

        // Trail VFX during dash
        MathVfx.doubleHelix(w, start.clone().add(0, 0.4, 0), Particle.CLOUD, 0.9, 1.6, 36);
        abilityActivate(p, WeaponDefinition.themedSpan("warmace", "« Air Dash »"), Color.fromRGB(224, 165, 95));

        // Remove dash state after a short delay
        new BukkitRunnable() {
            @Override
            public void run() {
                dashingPlayers.remove(p.getUniqueId());
            }
        }.runTaskLater(plugin, 15L);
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
            // 3rd-hit gravity pull: stuns jump by forcing downward motion + slowness.
            World w = target.getWorld();
            Location center = target.getLocation();
            double radius = 5.0;

            event.setDamage(event.getDamage() + 10.0); // ~5 hearts bonus.

            Color ember = Color.fromRGB(235, 125, 50);
            MathVfx.largeGroundVoidVortex(w, center.clone().add(0, 0.05, 0), 4.8, 0); // dark base for impact read
            MathVfx.ringDust(w, center.clone().add(0, 0.1, 0), ember, 1.2f, 0.06, radius, 120);
            MathVfx.fibonacciSphere(w, center.clone().add(0, 1, 0), Particle.FLAME, 1.4, 85);
            w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.1f);
            w.playSound(center, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.85f, 0.95f);

            // Apply status + repeated gravity impulse for 5 seconds.
            Set<UUID> affected = new HashSet<>();
            for (Entity e : w.getNearbyEntities(center, radius, 4, radius)) {
                if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) {
                    continue;
                }
                affected.add(le.getUniqueId());
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 4, true, true, true));
                le.setVelocity(le.getVelocity().add(new Vector(0, -0.35, 0)));
            }

            if (!affected.isEmpty()) {
                new BukkitRunnable() {
                    int t = 0;
                    @Override
                    public void run() {
                        t++;
                        for (UUID uid : new HashSet<>(affected)) {
                            Entity e = Bukkit.getEntity(uid);
                            if (!(e instanceof LivingEntity le) || !le.isValid()) {
                                affected.remove(uid);
                                continue;
                            }
                            if (le.getLocation().distanceSquared(center) > radius * radius * 4) {
                                continue;
                            }
                            le.setVelocity(le.getVelocity().add(new Vector(0, -0.22, 0)));
                        }
                        if (t >= 20) { // every 5 ticks for 100 ticks total (~5s)
                            cancel();
                        }
                    }
                }.runTaskTimer(plugin, 0L, 5L);
            }

            galacticChainHits.remove(id);
            galacticChainWindow.remove(id);
        }
    }

    private void voidEruption(Player p) {
        // VOID ERUPTION - Massive area void explosion with EXTENSIVE MathVfx
        if (!startCd(p, "voidbreaker:a1", 22_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("voidbreaker", "« Void Eruption »"), Color.fromRGB(120, 50, 200));

        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 0.1, 0);
        double radius = 12.0;

        // CHARGE PHASE - 4 seconds of building VFX using ALL MathVfx methods
        for (int i = 0; i < 80; i++) {
            final int step = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    double progress = step / 80.0;
                    double currentRadius = radius * progress;

                    // 1. Ground vortex forming
                    MathVfx.largeGroundVoidVortex(w, center, currentRadius, step);

                    // 2. Expanding rings from center
                    if (step % 4 == 0) {
                        MathVfx.ringDust(w, center, Color.fromRGB(60 + step, 20, 100 + step), 1.4f, 0.1, currentRadius * 0.9, 64);
                        MathVfx.ring(w, center.clone().add(0, 0.05, 0), Particle.SQUID_INK, currentRadius * 0.8, 48);
                    }

                    // 3. Double helix rising energy
                    if (step % 6 == 0) {
                        MathVfx.doubleHelix(w, center, Particle.DRAGON_BREATH, 1.0 + progress * 2.0, 3.0, 36);
                        MathVfx.doubleHelix(w, center.clone().add(0, 0.5, 0), Particle.SQUID_INK, 0.8 + progress * 1.5, 2.5, 32);
                    }

                    // 4. Nadir vortex frame (cage forming)
                    if (step % 10 == 0) {
                        MathVfx.nadirVortexFrame(w, center, currentRadius * 0.7, step, 5);
                    }

                    // 5. Logarithmic spiral pull effect
                    if (step % 8 == 0) {
                        MathVfx.logarithmicSpiralPull(w, center, 10, 24, step);
                    }

                    // 6. Vertical hoops rising
                    if (step % 12 == 0) {
                        MathVfx.verticalVoidHoops(w, center.clone().add(0, progress * 3, 0), currentRadius * 0.6, step, 4);
                    }

                    // 7. Epicycloid motes
                    MathVfx.epicycloidVoidMotes(w, center.clone().add(0, 0.1, 0), currentRadius * 0.8, step, 32);

                    // 8. Fibonacci sphere pulses
                    if (step % 15 == 0) {
                        MathVfx.fibonacciSphere(w, center.clone().add(0, 0.5 + progress * 2, 0), Particle.SQUID_INK, 1.0 + progress * 2, 40);
                    }

                    // 9. Black void bloom pulses
                    if (step % 20 == 0) {
                        MathVfx.blackVoidPulse(w, center, currentRadius * 0.5, step);
                    }

                    // Charging sounds
                    if (step % 16 == 0) {
                        w.playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.8f, 0.4f + (float)progress * 0.4f);
                    }
                }
            }.runTaskLater(plugin, i);
        }

        // EXPLOSION PHASE - MASSIVE VFX detonation
        new BukkitRunnable() {
            @Override
            public void run() {
                // DAMAGE AND EFFECTS
                for (Entity e : w.getNearbyEntities(center, radius * 1.2, 6, radius * 1.2)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;

                    le.damage(scaled(18.0), p);

                    if (le instanceof Player victim && victim.isBlocking()) {
                        damageShieldDurability(victim, 250);
                        victim.playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.2f, 0.9f);
                    }

                    Vector away = le.getLocation().toVector().subtract(center.toVector()).normalize();
                    away = away.multiply(2.8).setY(1.8);
                    le.setVelocity(away);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, true, true));
                }

                // PRIMARY EXPLOSION VFX
                MathVfx.voidShockwaveSet(w, center);
                MathVfx.blackVoidBloom(w, center, radius, 0);
                MathVfx.largeGroundVoidVortex(w, center, radius * 1.3, 0);

                // Rising spheres
                MathVfx.fibonacciSphere(w, center.clone().add(0, 1.0, 0), Particle.SQUID_INK, 4.0, 120);
                MathVfx.fibonacciSphere(w, center.clone().add(0, 2.0, 0), Particle.DRAGON_BREATH, 3.5, 100);
                MathVfx.fibonacciSphere(w, center.clone().add(0, 3.0, 0), Particle.SQUID_INK, 2.5, 80);

                // Multiple helixes shooting up
                MathVfx.doubleHelix(w, center, Particle.SQUID_INK, 2.5, 6.0, 72);
                MathVfx.doubleHelix(w, center.clone().add(0, 0.3, 0), Particle.DRAGON_BREATH, 2.0, 5.0, 64);
                MathVfx.doubleHelix(w, center.clone().add(0, 0.6, 0), Particle.REVERSE_PORTAL, 1.5, 4.0, 56);

                // Lissajous burst at top
                MathVfx.lissajousBurst(w, center.clone().add(0, 4.0, 0), Particle.SOUL_FIRE_FLAME, 4.0, 100);

                // Expanding ring sequence
                for (int ring = 0; ring < 12; ring++) {
                    final int r = ring;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            double rad = 2.0 + r * 1.5;
                            if (rad > radius * 1.5) return;
                            MathVfx.ringDust(w, center, Color.fromRGB(80 + r * 5, 20, 140 + r * 8), 2.0f - r * 0.1f, 0.1 + r * 0.05, rad, 72 - r * 4);
                            MathVfx.ring(w, center.clone().add(0, 0.1 + r * 0.06, 0), Particle.SQUID_INK, rad, 56);
                            MathVfx.ring(w, center.clone().add(0, 0.2 + r * 0.06, 0), Particle.REVERSE_PORTAL, rad * 0.9, 48);
                        }
                    }.runTaskLater(plugin, r * 2L);
                }

                // Delayed secondary explosions
                for (int burst = 0; burst < 5; burst++) {
                    final int b = burst;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            Location burstLoc = center.clone().add(
                                (Math.random() - 0.5) * radius * 0.8,
                                Math.random() * 2,
                                (Math.random() - 0.5) * radius * 0.8
                            );
                            MathVfx.blackVoidPulse(w, burstLoc, 3.0, b);
                            MathVfx.fibonacciSphere(w, burstLoc, Particle.DRAGON_BREATH, 1.5, 40);
                        }
                    }.runTaskLater(plugin, 10 + b * 8);
                }

                // Particle fountain using beam
                for (int i = 0; i < 60; i++) {
                    Vector velocity = new Vector(Math.random() - 0.5, Math.random() * 1.2 + 0.4, Math.random() - 0.5).normalize();
                    Location start = center.clone().add(velocity.clone().multiply(0.5));
                    MathVfx.beam(w, start, velocity, Particle.SQUID_INK, 3.0 + Math.random() * 2, 0.3);
                }

                w.spawnParticle(Particle.FLASH, center.clone().add(0, 1.5, 0), 12, 1.0, 1.0, 1.0, 0);

                // Epic sounds
                w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.6f);
                w.playSound(center, Sound.ENTITY_WITHER_SPAWN, 1.5f, 0.4f);
                w.playSound(center, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.3f, 0.5f);
                w.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 0.8f);
            }
        }.runTaskLater(plugin, 82L); // 4 second charge + 2 ticks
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

    private void iSeeYou(Player p) {
        // PHANTOM LUNGE - Aggressive shadow dash through enemies
        if (!startCd(p, "darkborn_spear:a1", 22_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Phantom Lunge »"), Color.fromRGB(20, 0, 40));

        World w = p.getWorld();
        Location start = p.getLocation().clone().add(0, 0.1, 0);

        // Find closest target in LoS or nearby
        LivingEntity target = traceBeamLiving(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 18.0);
        if (target == null) {
            double bestDist = Double.MAX_VALUE;
            for (Entity e : w.getNearbyEntities(start, 20, 6, 20)) {
                if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
                double d = le.getLocation().distanceSquared(start);
                if (d < bestDist) { bestDist = d; target = le; }
            }
        }
        if (target == null) { p.sendMessage("§5§oNo prey in sight..."); return; }

        final LivingEntity ft = target;
        final Location tLoc = target.getLocation().clone();
        Vector raw = tLoc.toVector().subtract(start.toVector()).setY(0);
        if (raw.lengthSquared() < 0.01) raw = new Vector(1, 0, 0);
        final Vector dDir = raw.normalize();
        final double dDist = Math.sqrt(start.distanceSquared(tLoc));

        // Shadow dash sequence using runTaskTimer
        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                tick++;
                if (!ft.isValid() || ft.isDead() || tick > 15) { cancel(); return; }

                double prog = tick / 15.0;
                Location here = p.getLocation().clone().add(0, 0.1, 0);

                // Gathering VFX (ticks 1-5)
                if (tick <= 5) {
                    double r = 2.5 * (1.0 - prog);
                    MathVfx.logarithmicSpiralPull(w, here, 8, 20, tick);
                    MathVfx.nadirVortexFrame(w, here, r, tick, 4);
                    MathVfx.epicycloidVoidMotes(w, here.clone().add(0, 0.5, 0), r, tick, 20);
                    MathVfx.ringDust(w, here, Color.fromRGB(10, 0, 20), 1.8f, 0.1, r, 40);
                    MathVfx.ring(w, here.clone().add(0, 0.05, 0), Particle.SQUID_INK, r, 36);
                    MathVfx.doubleHelix(w, here.clone().add(0, 0.2, 0), Particle.SQUID_INK, r * 0.6, 2.0, 20);
                    MathVfx.fibonacciSphere(w, here.clone().add(0, 1.0, 0), Particle.SQUID_INK, r * 0.5, 24);
                    w.playSound(here, Sound.ENTITY_WARDEN_HEARTBEAT, (float)(0.8 + prog * 0.4), (float)(0.5 + prog * 0.3));
                }

                // Dash (tick 6) - DEMONIC VELOCITY through shadows
                if (tick == 6) {
                    p.setVelocity(dDir.clone().multiply(4.0).setY(0.35));
                    
                    // ULTRA-DENSE DARK TRAIL - black + void particles
                    for (double d = 0; d <= dDist; d += 0.3) {
                        Location trail = start.clone().add(dDir.clone().multiply(d)).add(0, 0.8, 0);
                        // Core black trail
                        w.spawnParticle(Particle.SQUID_INK, trail, 20, 0.4, 0.4, 0.4, 0.05);
                        w.spawnParticle(Particle.ASH, trail, 25, 0.5, 0.5, 0.5, 0.02);
                        w.spawnParticle(Particle.SMOKE, trail, 15, 0.25, 0.25, 0.25, 0.02);
                        w.spawnParticle(Particle.LARGE_SMOKE, trail, 10, 0.3, 0.3, 0.3, 0.01);
                        // Void energy - excellent dark particles
                        w.spawnParticle(Particle.DRAGON_BREATH, trail, 12, 0.4, 0.3, 0.4, 0.03);
                        w.spawnParticle(Particle.REVERSE_PORTAL, trail, 8, 0.2, 0.2, 0.2, 0.08);
                        w.spawnParticle(Particle.SOUL_FIRE_FLAME, trail, 6, 0.3, 0.2, 0.3, 0.04);
                        // Pure black dust motes
                        w.spawnParticle(Particle.REDSTONE, trail, 8, 0.2, 0.2, 0.2, 0, new Particle.DustOptions(Color.fromRGB(0, 0, 0), 2.0f));
                        w.spawnParticle(Particle.REDSTONE, trail, 6, 0.2, 0.2, 0.2, 0, new Particle.DustOptions(Color.fromRGB(5, 0, 10), 1.5f));
                        MathVfx.ringDust(w, trail, Color.fromRGB(0, 0, 0), 2.5f, 0.0, 1.0, 40);
                        MathVfx.ringDust(w, trail, Color.fromRGB(10, 0, 20), 2.0f, 0.0, 0.8, 32);
                    }
                    
                    // Trail burst at destination - BLACK + VOID
                    Location dest = start.clone().add(dDir.clone().multiply(dDist));
                    w.spawnParticle(Particle.SQUID_INK, dest, 50, 2.0, 1.0, 2.0, 0.1);
                    w.spawnParticle(Particle.ASH, dest, 60, 2.5, 1.5, 2.5, 0.02);
                    w.spawnParticle(Particle.SMOKE, dest, 40, 2.0, 1.0, 2.0, 0.03);
                    w.spawnParticle(Particle.LARGE_SMOKE, dest, 30, 2.0, 1.0, 2.0, 0.02);
                    w.spawnParticle(Particle.DRAGON_BREATH, dest, 25, 1.8, 1.2, 1.8, 0.05);
                    w.spawnParticle(Particle.REVERSE_PORTAL, dest, 15, 1.5, 1.0, 1.5, 0.1);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, dest, 12, 1.5, 0.5, 1.5, 0.05);
                    
                    // DEVASTATING DASH DAMAGE - 60 to all in path
                    for (Entity e : w.getNearbyEntities(start, dDist, 4, dDist)) {
                        if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
                        Vector toE = le.getLocation().toVector().subtract(start.toVector()).setY(0);
                        double proj = toE.dot(dDir);
                        if (proj < 0 || proj > dDist) continue;
                        Vector c = start.toVector().add(dDir.clone().multiply(proj));
                        if (le.getLocation().toVector().distanceSquared(c) > 4.0) continue;
                        le.damage(scaled(35.0), p); // DASH DAMAGE: 35
                        le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 0, true, true, true));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, true, true, true));
                    }
                }

                // Impact (tick 8) - teleport behind, strike, MASSIVE AOE EXPLODE
                if (tick == 8) {
                    Location impactLoc = ft.getLocation().clone().add(0, 0.1, 0);
                    Vector tDir = ft.getLocation().getDirection().setY(0);
                    if (tDir.lengthSquared() < 0.001) tDir = new Vector(0, 0, 1);
                    tDir = tDir.normalize();
                    Location behind = impactLoc.clone().add(tDir.clone().multiply(-1.8));
                    behind.setYaw(ft.getLocation().getYaw());
                    p.teleport(behind);

                    MathVfx.verticalVoidHoops(w, impactLoc, 2.5, 0, 5);
                    MathVfx.nadirVortexFrame(w, impactLoc, 2.0, 0, 6);
                    MathVfx.epicycloidVoidMotes(w, impactLoc.clone().add(0, 0.5, 0), 2.5, 0, 30);
                    MathVfx.logarithmicSpiralPull(w, impactLoc, 10, 25, 0);
                    MathVfx.beamVoid(w, start, dDir, dDist, 0.25);

                    p.swingMainHand();
                    ft.damage(scaled(60.0), p); // PRIMARY IMPACT: 60
                    ft.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3, true, true, true));
                    ft.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 2, true, true, true));
                    ft.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, true, true, true));

                    // CATACLYSMIC AOE - 15 block radius, up to 55 damage
                    double aoeRadius = 15.0;
                    for (Entity e : w.getNearbyEntities(impactLoc, aoeRadius, 8, aoeRadius)) {
                        if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
                        double dist = le.getLocation().distance(impactLoc);
                        if (dist > aoeRadius) continue;
                        double dmg = scaled(55.0) * (1.0 - dist / aoeRadius); // MAX AOE: 55
                        if (dmg > 0) {
                            le.damage(dmg, p);
                            le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 120, 0, true, true, true));
                            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 1, true, true, true));
                            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, true, true, true));
                            // Knockback away
                            Vector away = le.getLocation().toVector().subtract(impactLoc.toVector()).normalize();
                            if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
                            le.setVelocity(away.multiply(2.0).setY(0.5));
                        }
                    }

                    // APOCALYPTIC BLACK VFX - STRICTLY BLACK PARTICLES ONLY
                    MathVfx.voidShockwaveSet(w, impactLoc);
                    MathVfx.blackVoidBloom(w, impactLoc, 12.0, 0);
                    MathVfx.largeGroundVoidVortex(w, impactLoc, 14.0, 0);
                    MathVfx.blackVoidPulse(w, impactLoc, 10.0, 0);
                    
                    // MASSIVE BLACK + VOID PARTICLE CLOUDS
                    w.spawnParticle(Particle.SQUID_INK, impactLoc.clone().add(0, 1, 0), 120, 4.0, 3.0, 4.0, 0.15);
                    w.spawnParticle(Particle.ASH, impactLoc.clone().add(0, 1.5, 0), 150, 5.0, 4.0, 5.0, 0.02);
                    w.spawnParticle(Particle.SMOKE, impactLoc.clone().add(0, 1, 0), 80, 4.0, 2.0, 4.0, 0.03);
                    w.spawnParticle(Particle.LARGE_SMOKE, impactLoc.clone().add(0, 0.5, 0), 80, 4.0, 1.5, 4.0, 0.05);
                    w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, impactLoc.clone().add(0, 2, 0), 40, 3.0, 2.0, 3.0, 0.02);
                    // Void energy clouds
                    w.spawnParticle(Particle.DRAGON_BREATH, impactLoc.clone().add(0, 1, 0), 60, 4.5, 3.0, 4.5, 0.04);
                    w.spawnParticle(Particle.REVERSE_PORTAL, impactLoc.clone().add(0, 2, 0), 50, 3.5, 2.5, 3.5, 0.1);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, impactLoc.clone().add(0, 0.5, 0), 40, 4.0, 1.0, 4.0, 0.05);
                    
                    // BLACK + VOID energy spheres
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 0.8, 0), Particle.SQUID_INK, 6.0, 250);
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 1.5, 0), Particle.ASH, 5.0, 200);
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 2.0, 0), Particle.SMOKE, 4.5, 160);
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 2.5, 0), Particle.LARGE_SMOKE, 4.0, 120);
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 3.0, 0), Particle.DRAGON_BREATH, 3.5, 100);
                    MathVfx.fibonacciSphere(w, impactLoc.clone().add(0, 1.0, 0), Particle.REVERSE_PORTAL, 3.0, 80);
                    
                    // Rising BLACK + VOID pillars
                    MathVfx.doubleHelix(w, impactLoc, Particle.SQUID_INK, 4.0, 8.0, 120);
                    MathVfx.doubleHelix(w, impactLoc.clone().add(0, 0.3, 0), Particle.ASH, 3.5, 7.0, 100);
                    MathVfx.doubleHelix(w, impactLoc.clone().add(0, 0.6, 0), Particle.SMOKE, 3.0, 6.0, 80);
                    MathVfx.doubleHelix(w, impactLoc.clone().add(0, 0.9, 0), Particle.DRAGON_BREATH, 2.5, 5.0, 64);
                    MathVfx.doubleHelix(w, impactLoc.clone().add(0, 1.2, 0), Particle.REVERSE_PORTAL, 2.0, 4.5, 48);
                    
                    // Expanding BLACK + VOID rings
                    for (int ring = 0; ring < 15; ring++) {
                        double rad = 2.0 + ring * 1.2;
                        MathVfx.ringDust(w, impactLoc, Color.fromRGB(0, 0, 0), 2.5f - ring * 0.1f, 0.1 + ring * 0.02, rad, 80);
                        MathVfx.ringDust(w, impactLoc, Color.fromRGB(5, 0, 10), 2.0f - ring * 0.08f, 0.05 + ring * 0.02, rad * 0.9, 68);
                        MathVfx.ring(w, impactLoc.clone().add(0, 0.05 + ring * 0.04, 0), Particle.SQUID_INK, rad, 64);
                        MathVfx.ring(w, impactLoc.clone().add(0, 0.08 + ring * 0.04, 0), Particle.ASH, rad * 0.9, 56);
                        MathVfx.ring(w, impactLoc.clone().add(0, 0.11 + ring * 0.04, 0), Particle.DRAGON_BREATH, rad * 0.8, 48);
                    }
                    
                    // BLACK + VOID burst effects
                    MathVfx.lissajousBurst(w, impactLoc.clone().add(0, 2.5, 0), Particle.SQUID_INK, 5.0, 120);
                    MathVfx.lissajousBurst(w, impactLoc.clone().add(0, 1.5, 0), Particle.DRAGON_BREATH, 4.5, 100);
                    MathVfx.lissajousBurst(w, impactLoc.clone().add(0, 0.5, 0), Particle.REVERSE_PORTAL, 4.0, 80);
                    MathVfx.lissajousBurst(w, impactLoc.clone().add(0, 3.0, 0), Particle.SOUL_FIRE_FLAME, 3.5, 60);
                    
                    // Screen shake + black energy
                    w.spawnParticle(Particle.FLASH, impactLoc.clone().add(0, 1, 0), 25, 2.0, 2.0, 2.0, 0);
                    w.spawnParticle(Particle.CRIT, impactLoc.clone().add(0, 1, 0), 80, 3.0, 2.0, 3.0, 0.5);
                    
                    // BLACK magic motes - pure black dust
                    for (int i = 0; i < 40; i++) {
                        double angle = Math.random() * Math.PI * 2;
                        double dist = Math.random() * 6;
                        Location motes = impactLoc.clone().add(Math.cos(angle) * dist, 0.5 + Math.random() * 3, Math.sin(angle) * dist);
                        w.spawnParticle(Particle.REDSTONE, motes, 3, 0.1, 0.1, 0.1, 0, new Particle.DustOptions(Color.fromRGB(0, 0, 0), 2.0f));
                        w.spawnParticle(Particle.REDSTONE, motes, 2, 0.1, 0.1, 0.1, 0, new Particle.DustOptions(Color.fromRGB(5, 0, 10), 1.8f));
                    }

                    // OMINOUS SOUND LAYERING
                    w.playSound(impactLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.5f, 0.3f);
                    w.playSound(impactLoc, Sound.ENTITY_ENDERMAN_SCREAM, 2.0f, 0.5f);
                    w.playSound(impactLoc, Sound.ENTITY_WITHER_SPAWN, 1.5f, 0.4f);
                    w.playSound(impactLoc, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
                    w.playSound(impactLoc, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.5f, 0.4f);
                    w.playSound(impactLoc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.6f);
                    w.playSound(impactLoc, Sound.ENTITY_GHAST_DEATH, 0.8f, 0.3f);
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /**
     * VOID ZENITH - APOCALYPTIC BLACK HOLE COLLAPSE
     * 60s cooldown, 50 explosion + 40 implosion damage, MAXIMUM VFX
     */
    private void voidZenith(Player p) {
        UUID pid = p.getUniqueId();
        if (!startCd(p, "darkborn_spear:a2", 60_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Void Zenith »"), Color.fromRGB(0, 0, 0));

        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 0.1, 0);
        double radius = 22.0;

        // PHASE 1: APOCALYPTIC CHARGE-UP (3 seconds of black void gathering)
        w.playSound(center, Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.2f);
        w.playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, 0.8f, 0.4f);

        // Charging rings that spiral inward - CATACLYSMIC BLACK VFX
        for (int i = 0; i < 25; i++) {
            final int step = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    double r = radius * (1.0 - step / 25.0);
                    MathVfx.ringDust(w, center, Color.fromRGB(0, 0, 0), 2.5f, 0.15, r, 100);
                    MathVfx.ringDust(w, center, Color.fromRGB(10, 0, 20), 2.0f, 0.1, r * 0.9, 80);
                    MathVfx.ring(w, center.clone().add(0, 0.06 * step, 0), Particle.SQUID_INK, r, 72);
                    MathVfx.ring(w, center.clone().add(0, 0.1 * step, 0), Particle.ASH, r * 0.95, 64);
                    MathVfx.ring(w, center.clone().add(0, 0.04 * step, 0), Particle.SMOKE, r * 0.8, 56);

                    // Spiral pull effect - BLACK VORTEX
                    MathVfx.logarithmicSpiralPull(w, center, 10, 40, step * 4);

                    // DENSE BLACK + VOID PARTICLES
                    w.spawnParticle(Particle.SQUID_INK, center, 40, r * 0.6, 2.5, r * 0.6, 0.03);
                    w.spawnParticle(Particle.ASH, center, 35, r * 0.5, 2.0, r * 0.5, 0.02);
                    w.spawnParticle(Particle.SMOKE, center, 30, r * 0.4, 1.8, r * 0.4, 0.02);
                    w.spawnParticle(Particle.LARGE_SMOKE, center, 25, r * 0.5, 1.5, r * 0.5, 0.03);
                    w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center, 15, r * 0.4, 1.5, r * 0.4, 0.02);
                    // Excellent void particles
                    w.spawnParticle(Particle.DRAGON_BREATH, center, 25, r * 0.5, 2.0, r * 0.5, 0.02);
                    w.spawnParticle(Particle.REVERSE_PORTAL, center, 20, r * 0.4, 1.8, r * 0.4, 0.08);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 15, r * 0.5, 1.5, r * 0.5, 0.04);

                    // BLACK energy motes - pure black dust
                    for (int j = 0; j < 8; j++) {
                        double angle = Math.random() * Math.PI * 2;
                        double dist = Math.random() * r;
                        Location motes = center.clone().add(Math.cos(angle) * dist, 0.5 + Math.random() * 3, Math.sin(angle) * dist);
                        w.spawnParticle(Particle.REDSTONE, motes, 2, 0.1, 0.1, 0.1, 0, new Particle.DustOptions(Color.fromRGB(0, 0, 0), 2.5f));
                        w.spawnParticle(Particle.REDSTONE, motes, 1, 0.1, 0.1, 0.1, 0, new Particle.DustOptions(Color.fromRGB(8, 0, 16), 2.0f));
                    }

                    // Sound buildup - ominous
                    if (step % 3 == 0) {
                        w.playSound(center, Sound.BLOCK_PORTAL_AMBIENT, (float)(0.5 + step * 0.02), (float)(0.6 - step * 0.015));
                    }
                    if (step % 5 == 0) {
                        w.playSound(center, Sound.ENTITY_WARDEN_HEARTBEAT, (float)(0.4 + step * 0.03), 0.3f);
                    }
                }
            }.runTaskLater(plugin, i * 2L);
        }

        // PHASE 2: THE COLLAPSE (Devastating gravitational pull)
        new BukkitRunnable() {
            @Override
            public void run() {
                w.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 0.3f);
                w.playSound(center, Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.4f);

                // CRUSHING PULL - 5x stronger
                for (Entity e : w.getNearbyEntities(center, radius * 1.5, 10, radius * 1.5)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;

                    Vector toCenter = center.toVector().subtract(le.getLocation().toVector()).normalize().multiply(5.0).setY(0.6);
                    le.setVelocity(le.getVelocity().add(toCenter));
                    
                    // Pre-damage during collapse
                    le.damage(scaled(15.0), p);
                }

                // BLACK VORTEX VFX - Maximum density
                MathVfx.largeGroundVoidVortex(w, center, radius, 0);
                MathVfx.nadirVortexFrame(w, center, radius * 0.8, 0, 8);
                MathVfx.epicycloidVoidMotes(w, center, radius * 0.7, 0, 120);
                MathVfx.blackVoidBloom(w, center, radius * 0.8, 0);
                MathVfx.blackVoidPulse(w, center, radius * 0.6, 0);
                
                // BLACK + VOID clouds
                w.spawnParticle(Particle.SQUID_INK, center, 80, 4.0, 2.0, 4.0, 0.08);
                w.spawnParticle(Particle.ASH, center, 100, 5.0, 3.0, 5.0, 0.02);
                w.spawnParticle(Particle.SMOKE, center, 70, 4.0, 2.0, 4.0, 0.04);
                w.spawnParticle(Particle.LARGE_SMOKE, center, 50, 3.0, 2.0, 3.0, 0.03);
                w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center, 30, 3.0, 2.0, 3.0, 0.02);
                w.spawnParticle(Particle.DRAGON_BREATH, center, 60, 4.5, 2.5, 4.5, 0.04);
                w.spawnParticle(Particle.REVERSE_PORTAL, center, 40, 3.5, 2.0, 3.5, 0.1);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 30, 4.0, 1.5, 4.0, 0.05);
            }
        }.runTaskLater(plugin, 50L);

        // PHASE 3: THE CATACLYSM (Explosion that annihilates everything)
        new BukkitRunnable() {
            @Override
            public void run() {
                Location blastCenter = p.getLocation().clone().add(0, 0.1, 0);

                // APOCALYPTIC EXPLOSION SOUNDS
                w.playSound(blastCenter, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 0.4f);
                w.playSound(blastCenter, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.0f, 0.5f);
                w.playSound(blastCenter, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0f, 0.3f);
                w.playSound(blastCenter, Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 0.25f);
                w.playSound(blastCenter, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5f, 0.4f);
                w.playSound(blastCenter, Sound.ENTITY_WITHER_DEATH, 1.2f, 0.3f);
                w.playSound(blastCenter, Sound.ENTITY_GHAST_DEATH, 1.0f, 0.2f);

                // CATACLYSMIC BLACK VFX - STRICTLY BLACK PARTICLES
                MathVfx.voidShockwaveSet(w, blastCenter);
                MathVfx.blackVoidBloom(w, blastCenter, radius * 1.5, 0);
                MathVfx.blackVoidPulse(w, blastCenter, radius * 1.2, 0);
                
                // Giant BLACK + VOID spheres
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.5, 0), Particle.SQUID_INK, 8.0, 350);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.5, 0), Particle.ASH, 7.0, 300);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 2.0, 0), Particle.SMOKE, 6.0, 250);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 2.5, 0), Particle.LARGE_SMOKE, 5.0, 200);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 3.0, 0), Particle.CAMPFIRE_COSY_SMOKE, 4.5, 150);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 2.0, 0), Particle.DRAGON_BREATH, 6.5, 280);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.8, 0), Particle.REVERSE_PORTAL, 5.5, 220);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.2, 0), Particle.SOUL_FIRE_FLAME, 4.0, 180);

                // Chaotic rising BLACK + VOID pillars
                MathVfx.doubleHelix(w, blastCenter, Particle.SQUID_INK, 5.0, 9.0, 160);
                MathVfx.doubleHelix(w, blastCenter.clone().add(0, 0.5, 0), Particle.ASH, 4.5, 8.0, 140);
                MathVfx.doubleHelix(w, blastCenter.clone().add(0, 1.0, 0), Particle.DRAGON_BREATH, 4.0, 7.0, 120);
                MathVfx.doubleHelix(w, blastCenter.clone().add(0, 1.5, 0), Particle.REVERSE_PORTAL, 3.5, 6.0, 100);
                MathVfx.doubleHelix(w, blastCenter.clone().add(0, 2.0, 0), Particle.SOUL_FIRE_FLAME, 3.0, 5.5, 80);

                // EXPANDING DESTRUCTION RINGS - BLACK + VOID
                for (int ring = 0; ring < 20; ring++) {
                    final int rStep = ring;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            double r = 2.0 + rStep * 1.3;
                            if (r > radius * 1.6) return;
                            MathVfx.ringDust(w, blastCenter, Color.fromRGB(0, 0, 0), 3.0f, 0.05, r, 140);
                            MathVfx.ringDust(w, blastCenter, Color.fromRGB(15, 0, 30), 2.4f, 0.08, r * 0.9, 120);
                            MathVfx.ring(w, blastCenter.clone().add(0, 0.05, 0), Particle.SQUID_INK, r, 120);
                            MathVfx.ring(w, blastCenter.clone().add(0, 0.08, 0), Particle.ASH, r * 0.95, 100);
                            MathVfx.ring(w, blastCenter.clone().add(0, 0.11, 0), Particle.DRAGON_BREATH, r * 0.9, 88);
                            MathVfx.ring(w, blastCenter.clone().add(0, 0.14, 0), Particle.REVERSE_PORTAL, r * 0.85, 76);
                        }
                    }.runTaskLater(plugin, rStep * 2L);
                }

                // Particle storm - DENSE BLACK + VOID CLOUDS
                w.spawnParticle(Particle.SQUID_INK, blastCenter.clone().add(0, 1, 0), 150, 6.0, 4.0, 6.0, 0.2);
                w.spawnParticle(Particle.ASH, blastCenter.clone().add(0, 2, 0), 200, 7.0, 5.0, 7.0, 0.03);
                w.spawnParticle(Particle.DRAGON_BREATH, blastCenter.clone().add(0, 1, 0), 100, 6.5, 4.0, 6.5, 0.06);
                w.spawnParticle(Particle.REVERSE_PORTAL, blastCenter.clone().add(0, 3, 0), 80, 5.0, 3.0, 5.0, 0.12);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, blastCenter.clone().add(0, 0.8, 0), 60, 5.0, 2.0, 5.0, 0.06);
                w.spawnParticle(Particle.LARGE_SMOKE, blastCenter.clone().add(0, 0.5, 0), 100, 6.0, 2.0, 6.0, 0.06);
                w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, blastCenter.clone().add(0, 3, 0), 80, 5.0, 3.0, 5.0, 0.05);
                w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, blastCenter.clone().add(0, 4, 0), 40, 4.0, 2.0, 4.0, 0.03);

                // Screen shake and impact
                w.spawnParticle(Particle.FLASH, blastCenter.clone().add(0, 1, 0), 25, 3.0, 3.0, 3.0, 0);
                w.spawnParticle(Particle.CRIT, blastCenter.clone().add(0, 1, 0), 100, 4.0, 3.0, 4.0, 0.6);
                w.spawnParticle(Particle.ENCHANTED_HIT, blastCenter.clone().add(0, 1, 0), 80, 3.5, 2.5, 3.5, 0.4);

                // CATASTROPHIC DAMAGE - 50 to ALL enemies
                for (Entity e : w.getNearbyEntities(blastCenter, radius * 1.3, 8, radius * 1.3)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;

                    // VIOLENT KNOCKBACK
                    Vector away = le.getLocation().toVector().subtract(blastCenter.toVector()).normalize();
                    if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
                    away = away.multiply(6.0).setY(2.0);
                    le.setVelocity(away);

                    // 50 DAMAGE - ANNIHILATION
                    le.damage(scaled(50.0), p);

                    // Severe debuffs
                    le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 300, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 300, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 2, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 100, 0, true, true, true));
                }
            }
        }.runTaskLater(plugin, 70L);

        // PHASE 4: SINGULARITY IMPLOSION - The final death blow
        new BukkitRunnable() {
            @Override
            public void run() {
                Location singularity = p.getLocation().clone().add(0, 0.1, 0);

                // DEATH SOUNDS
                w.playSound(singularity, Sound.ENTITY_WITHER_DEATH, 2.0f, 0.2f);
                w.playSound(singularity, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 0.4f);
                w.playSound(singularity, Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.3f);
                w.playSound(singularity, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.0f, 0.5f);

                // SINGULARITY VFX - Maximum BLACK energy
                MathVfx.blackVoidBloom(w, singularity, 8.0, 0);
                MathVfx.blackVoidPulse(w, singularity, 6.0, 0);
                MathVfx.logarithmicSpiralPull(w, singularity, 15, 50, 0);
                MathVfx.nadirVortexFrame(w, singularity, 5.0, 0, 10);

                // Collapsing BLACK rings
                for (int i = 0; i < 12; i++) {
                    final int step = i;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            double r = 15.0 - step * 1.3;
                            if (r < 1.0) r = 1.0;
                            MathVfx.ringDust(w, singularity, Color.fromRGB(0, 0, 0), 3.5f, 0.0, r, 100);
                            MathVfx.ringDust(w, singularity, Color.fromRGB(20, 0, 40), 2.8f, 0.0, r * 0.9, 80);
                            MathVfx.ring(w, singularity.clone().add(0, 0.12 * step, 0), Particle.SQUID_INK, r, 72);
                            MathVfx.ring(w, singularity.clone().add(0, 0.18 * step, 0), Particle.ASH, r * 0.9, 60);
                            MathVfx.ring(w, singularity.clone().add(0, 0.24 * step, 0), Particle.SMOKE, r * 0.85, 48);
                        }
                    }.runTaskLater(plugin, i);
                }

                // BLACK + VOID particle implosion
                w.spawnParticle(Particle.SQUID_INK, singularity, 100, 4.0, 3.0, 4.0, 0.2);
                w.spawnParticle(Particle.ASH, singularity, 120, 4.0, 3.0, 4.0, 0.05);
                w.spawnParticle(Particle.DRAGON_BREATH, singularity, 80, 3.5, 2.5, 3.5, 0.08);
                w.spawnParticle(Particle.REVERSE_PORTAL, singularity, 60, 2.5, 2.0, 2.5, 0.15);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, singularity, 40, 2.0, 1.5, 2.0, 0.06);
                w.spawnParticle(Particle.SMOKE, singularity, 80, 3.0, 2.0, 3.0, 0.1);
                w.spawnParticle(Particle.LARGE_SMOKE, singularity, 60, 2.0, 2.0, 2.0, 0.08);
                w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, singularity.clone().add(0, 2, 0), 50, 2.0, 2.0, 2.0, 0.05);

                // FINAL IMPLOSION - CRUSHING GRIP
                for (Entity e : w.getNearbyEntities(singularity, 18.0, 8, 18.0)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;

                    // CRUSHING PULL TO CENTER
                    Vector toCenter = singularity.toVector().subtract(le.getLocation().toVector()).normalize().multiply(6.0).setY(1.2);
                    le.setVelocity(toCenter);

                    // FINAL DEATH BLOW - 40 DAMAGE
                    le.damage(scaled(40.0), p);

                    // Maximum debuffs
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 120, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 3, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 200, 2, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 200, 0, true, true, true));
                }

                // Final burst
                w.spawnParticle(Particle.FLASH, singularity.clone().add(0, 1, 0), 15, 2.0, 2.0, 2.0, 0);
                w.spawnParticle(Particle.CRIT, singularity.clone().add(0, 1, 0), 60, 3.0, 2.0, 3.0, 0.5);
            }
        }.runTaskLater(plugin, 110L);
        
        // PHASE 5: VOID AFTERMATH - Lingering dark energy
        new BukkitRunnable() {
            @Override
            public void run() {
                Location aftermath = p.getLocation().clone().add(0, 0.1, 0);
                
                // Lingering BLACK + VOID cloud
                for (int i = 0; i < 20; i++) {
                    final int step = i;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            w.spawnParticle(Particle.SQUID_INK, aftermath, 15, 5.0, 1.0, 5.0, 0.03);
                            w.spawnParticle(Particle.ASH, aftermath, 20, 6.0, 2.0, 6.0, 0.01);
                            w.spawnParticle(Particle.DRAGON_BREATH, aftermath, 12, 5.5, 1.5, 5.5, 0.02);
                            w.spawnParticle(Particle.REVERSE_PORTAL, aftermath, 8, 4.0, 1.0, 4.0, 0.05);
                            w.spawnParticle(Particle.SOUL_FIRE_FLAME, aftermath, 6, 4.0, 0.5, 4.0, 0.02);
                            w.spawnParticle(Particle.SMOKE, aftermath, 12, 4.0, 1.0, 4.0, 0.02);
                            w.spawnParticle(Particle.LARGE_SMOKE, aftermath, 8, 3.0, 1.0, 3.0, 0.01);
                        }
                    }.runTaskLater(plugin, i * 10L);
                }
            }
        }.runTaskLater(plugin, 150L);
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

    private void tidalWave(Player p) {
        LivingEntity target = traceBeamLiving(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 16.0);
        if (target == null) return;
        if (!startCd(p, "poseidons_trident:a1", 12_000L)) return;

        World w = p.getWorld();
        abilityActivate(p, WeaponDefinition.themedSpan("poseidons_trident", "« Tidal Wave »"), Color.fromRGB(0, 180, 255));

        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location start = p.getLocation();
        double maxLen = 16.0;
        double len = Math.min(maxLen, resolveBeamBlockLength(eye, dir, maxLen));
        Location end = start.clone().add(dir.clone().multiply(len));

        // Water wave beam effect
        MathVfx.beamBetween(w, eye, end, Color.fromRGB(0, 180, 255), 1.2f, 0.2);
        MathVfx.ringDust(w, end.clone().add(0, 0.7, 0), Color.fromRGB(0, 150, 255), 1.4f, 0.15, 2.5, 64);
        MathVfx.fibonacciSphere(w, end.clone().add(0, 1.2, 0), Particle.DRIPPING_WATER, 1.8, 70);

        // Push back all enemies in the wave path
        for (Entity e : w.getNearbyEntities(end, 4.0, 3.0, 4.0)) {
            if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
            le.damage(scaled(12.0), p);
            Vector push = dir.clone().multiply(1.8).setY(0.4);
            le.setVelocity(push);
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, true, true, true));
        }

        w.spawnParticle(Particle.SPLASH, end, 120, 1.5, 0.5, 1.5, 0.15);
        w.spawnParticle(Particle.BUBBLE, end, 60, 1.0, 0.3, 1.0, 0.05);
        w.playSound(end, Sound.ENTITY_GENERIC_SPLASH, 1.0f, 0.8f);
        w.playSound(end, Sound.AMBIENT_UNDERWATER_EXIT, 0.8f, 0.6f);
    }

    private void whirlpool(Player p) {
        if (!startCd(p, "poseidons_trident:a2", 22_000L)) return;
        World w = p.getWorld();
        abilityActivate(p, WeaponDefinition.themedSpan("poseidons_trident", "« Whirlpool »"), Color.fromRGB(0, 140, 255));

        Location center = p.getLocation().add(0, 0.5, 0);
        double radius = 8.0;

        // Whirlpool visual effect with expanding blue rings
        for (int shell = 0; shell < 5; shell++) {
            double r = radius * (0.25 + shell * 0.15);
            MathVfx.ringDust(w, center, Color.fromRGB(0, 140, 255), 1.2f + shell * 0.06f, 0.08, r, 56);
            MathVfx.ringDust(w, center.clone().add(0, 0.3 * shell, 0), Color.fromRGB(0, 180, 255), 0.9f, 0.05, r * 0.8, 40);
        }

        // Water spiral effect
        MathVfx.doubleHelix(w, center.clone().add(0, 0.2, 0), Particle.DRIPPING_WATER, 2.5, 2.0, 36);
        w.spawnParticle(Particle.SPLASH, center, 150, 2.0, 0.5, 2.0, 0.1);
        w.spawnParticle(Particle.BUBBLE, center, 100, 1.5, 0.3, 1.5, 0.08);
        w.spawnParticle(Particle.FISHING, center, 30, 1.0, 0.2, 1.0, 0.05);
        w.playSound(center, Sound.AMBIENT_UNDERWATER_ENTER, 1.0f, 0.7f);
        w.playSound(center, Sound.ENTITY_BOAT_PADDLE_WATER, 0.9f, 0.5f);

        // Pull enemies to center and apply drowning/slow effects
        for (Entity e : w.getNearbyEntities(center, radius, 4.0, radius)) {
            if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;

            // Pull toward center
            Vector toCenter = center.toVector().subtract(le.getLocation().toVector()).normalize().multiply(0.8).setY(-0.2);
            le.setVelocity(le.getVelocity().add(toCenter));

            le.damage(scaled(10.0), p);
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 2, true, true, true));
            // Drowning effect
            le.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 1, 0, true, true, true));
            le.setRemainingAir(0);
        }
    }

    private void worldSlice(Player p) {
        if (!startCd(p, "worldsplitter_axe:a1", 14_000L)) return;
        World w = p.getWorld();
        abilityActivate(p, WeaponDefinition.themedSpan("worldsplitter_axe", "« War Cry »"), Color.fromRGB(150, 150, 150));

        // Apply Strength II and Speed II buffs
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 1200, 1, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 1200, 1, true, true, true));

        // VFX
        Location c = p.getLocation().add(0, 0.5, 0);
        MathVfx.ringDust(w, c, Color.fromRGB(180, 180, 180), 1.4f, 0.1, 2.8, 56);
        MathVfx.ringDust(w, c.clone().add(0, 0.8, 0), Color.fromRGB(220, 220, 220), 1.0f, 0.05, 2.2, 44);
        MathVfx.fibonacciSphere(w, c.clone().add(0, 1.2, 0), Particle.CRIT, 2.0, 60);
        w.spawnParticle(Particle.ANGRY_VILLAGER, c.clone().add(0, 1.5, 0), 15, 0.8, 0.5, 0.8, 0);

        p.playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.8f, 0.85f);
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5f, 0.6f);
    }

    private void ruinEdge(Player p) {
        if (!startCd(p, "worldsplitter_axe:a2", 26_000L)) return;
        World w = p.getWorld();
        abilityActivate(p, WeaponDefinition.themedSpan("worldsplitter_axe", "« Ruin's Edge »"), Color.fromRGB(120, 120, 120));

        // Empower next 3 hits
        worldsplitterEmpowered.put(p.getUniqueId(), 3);

        // VFX
        Location c = p.getLocation().add(0, 0.8, 0);
        MathVfx.ringDust(w, c, Color.fromRGB(60, 60, 60), 1.3f, 0.1, 2.5, 48);
        MathVfx.ring(w, c, Particle.SMOKE, 2.0, 32);
        w.spawnParticle(Particle.LAVA, c, 20, 0.5, 0.3, 0.5, 0.1);

        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.7f, 0.6f);
        p.playSound(p.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 0.9f, 0.5f);

        // Remove empowerment after 15 seconds if not used
        new BukkitRunnable() {
            @Override
            public void run() {
                worldsplitterEmpowered.remove(p.getUniqueId());
            }
        }.runTaskLater(plugin, 300L);
    }

    private void gildedComet(Player p) {
        // SOLAR RECKONING - Golden aerial counter-strike
        if (!startCd(p, "lightborn_spear:a1", 22_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("lightborn_spear", "« Solar Reckoning »"), Color.fromRGB(255, 215, 50));

        World w = p.getWorld();
        Location start = p.getLocation().clone().add(0, 0.1, 0);
        double searchRadius = 18.0;

        LivingEntity target = traceBeamLiving(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 18.0);
        if (target == null) {
            double bestDist = Double.MAX_VALUE;
            for (Entity e : w.getNearbyEntities(start, searchRadius, 6, searchRadius)) {
                if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
                double d = le.getLocation().distanceSquared(start);
                if (d < bestDist) { bestDist = d; target = le; }
            }
        }
        if (target == null) { p.sendMessage("§e§oNo foe to judge..."); return; }

        final LivingEntity ft = target;

        // PHASE 1: Golden aura gathers (0.5s = 10 ticks)
        for (int i = 0; i < 10; i++) {
            final int step = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    double progress = step / 10.0;
                    double r = 2.5 * (1.0 - progress);

                    MathVfx.spiralBeamGold(w, start.clone().add(0, 3.0, 0), new Vector(0, -1, 0), 3.0, 0.2, 0.3, 2.0);
                    MathVfx.fibonacciSphere(w, start.clone().add(0, 2.5, 0), Particle.END_ROD, r * 0.8, 30);

                    if (step % 2 == 0) {
                        MathVfx.ringDust(w, start, Color.fromRGB(255, 240, 120), 1.8f, 0.1, r, 40);
                        MathVfx.ringDust(w, start.clone().add(0, 0.3, 0), Color.fromRGB(255, 220, 80), 1.4f, 0.05, r * 0.7, 32);
                        MathVfx.ring(w, start.clone().add(0, 0.05, 0), Particle.END_ROD, r, 36);
                        MathVfx.ring(w, start.clone().add(0, 0.08, 0), Particle.FIREWORK, r * 0.8, 32);
                    }
                    if (step % 3 == 0) {
                        MathVfx.doubleHelix(w, start.clone().add(0, 0.2, 0), Particle.END_ROD, r * 0.6, 2.0, 20);
                    }
                    if (step % 4 == 0) {
                        MathVfx.fibonacciSphere(w, start.clone().add(0, 1.0, 0), Particle.END_ROD, r * 0.5, 24);
                    }
                    if (step % 5 == 0) {
                        MathVfx.lissajousBurst(w, start.clone().add(0, 1.5, 0), Particle.END_ROD, r, 30);
                    }
                    w.playSound(start, Sound.BLOCK_BEACON_AMBIENT, (float)(0.5 + progress * 0.5), (float)(1.2 + progress * 0.3));
                }
            }.runTaskLater(plugin, i);
        }

        // PHASE 2: Golden spear throw + vault + slam
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!ft.isValid() || ft.isDead()) return;

                Location targetNow = ft.getLocation().clone().add(0, 0.1, 0);
                Vector rawNow = targetNow.toVector().subtract(start.toVector());
                double distNow = rawNow.length();
                if (distNow < 0.1) { rawNow = new Vector(0, 0, 1); distNow = 1.0; }
                Vector dirNow = rawNow.clone().normalize();

                MathVfx.beamGoldWide(w, start.clone().add(0, 1.2, 0), dirNow, distNow, 0.2, 1.5, 4);
                MathVfx.beamBetween(w, start.clone().add(0, 1.2, 0), targetNow.clone().add(0, 1, 0), Color.fromRGB(255, 240, 150), 1.4f, 0.15);

                for (double d = 0; d <= distNow; d += 0.4) {
                    Location trail = start.clone().add(dirNow.clone().multiply(d)).add(0, 1.2, 0);
                    w.spawnParticle(Particle.END_ROD, trail, 2, 0.1, 0.1, 0.1, 0.02);
                    w.spawnParticle(Particle.FIREWORK, trail, 1, 0.05, 0.05, 0.05, 0.01);
                    if ((int)(d * 2.5) % 3 == 0) {
                        MathVfx.ringDust(w, trail, Color.fromRGB(255, 230, 100), 1.0f, 0.0, 0.4, 12);
                    }
                }

                Vector vaultDir = dirNow.clone().multiply(-0.6);
                vaultDir.setY(1.2);
                if (vaultDir.lengthSquared() > 0.001) {
                    vaultDir.normalize();
                    p.setVelocity(vaultDir.multiply(1.8));
                }

                MathVfx.fibonacciSphere(w, targetNow.clone().add(0, 1.0, 0), Particle.END_ROD, 2.5, 60);
                MathVfx.doubleHelix(w, targetNow.clone().add(0, 0.5, 0), Particle.END_ROD, 2.0, 3.0, 40);
                for (int ring = 0; ring < 5; ring++) {
                    double rad = 1.0 + ring * 0.8;
                    MathVfx.ringDust(w, targetNow, Color.fromRGB(255, 220 + ring * 5, 80 + ring * 10), 1.6f - ring * 0.1f, 0.1 + ring * 0.04, rad, 40);
                    MathVfx.ring(w, targetNow.clone().add(0, 0.05 + ring * 0.03, 0), Particle.END_ROD, rad, 32);
                    MathVfx.ring(w, targetNow.clone().add(0, 0.08 + ring * 0.03, 0), Particle.FIREWORK, rad * 0.9, 28);
                }

                ft.damage(scaled(25.0), p);
                ft.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, true, true, true));

                new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (!ft.isValid() || ft.isDead()) return;

                        Location above = ft.getLocation().clone().add(0, 8.0, 0);
                        p.teleport(above);
                        p.setVelocity(new Vector(0, -0.5, 0));

                        for (int i = 0; i < 8; i++) {
                            final int dropStep = i;
                            new BukkitRunnable() {
                                @Override
                                public void run() {
                                    Location drop = above.clone().add(0, -dropStep * 0.5, 0);
                                    MathVfx.ringDust(w, drop, Color.fromRGB(255, 240, 120), 1.5f, 0.0, 1.5, 24);
                                    MathVfx.ring(w, drop, Particle.END_ROD, 1.2, 20);
                                    w.spawnParticle(Particle.FIREWORK, drop, 8, 0.3, 0.3, 0.3, 0.05);
                                }
                            }.runTaskLater(plugin, i);
                        }

                        new BukkitRunnable() {
                            @Override
                            public void run() {
                                if (!ft.isValid() || ft.isDead()) return;

                                p.swingMainHand();
                                ft.damage(scaled(40.0), p);

                                Location impactNow = ft.getLocation().clone().add(0, 0.1, 0);

                                // MASSIVE GOLDEN AOE EXPLOSION - hits ALL nearby enemies
                                double aoeRadius = 12.0;
                                for (Entity e : w.getNearbyEntities(impactNow, aoeRadius, 6, aoeRadius)) {
                                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
                                    double dist = le.getLocation().distance(impactNow);
                                    if (dist > aoeRadius) continue;
                                    double dmg = scaled(30.0) * (1.0 - dist / aoeRadius);
                                    if (dmg > 0) {
                                        le.damage(dmg, p);
                                        le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 80, 0, true, true, true));
                                        le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 1, true, true, true));
                                        // Knockback away from impact
                                        Vector away = le.getLocation().toVector().subtract(impactNow.toVector()).normalize();
                                        if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
                                        away = away.multiply(2.0).setY(0.8);
                                        le.setVelocity(away);
                                    }
                                }

                                Vector knockback = ft.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0).normalize().multiply(1.5).setY(0.6);
                                ft.setVelocity(knockback);
                                ft.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 1, true, true, true));
                                ft.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, true, true, true));

                                // MASSIVE GOLDEN VFX
                                MathVfx.lissajousBurst(w, impactNow.clone().add(0, 1.0, 0), Particle.END_ROD, 5.0, 100);
                                MathVfx.lissajousBurst(w, impactNow.clone().add(0, 0.5, 0), Particle.FIREWORK, 4.0, 80);
                                MathVfx.lissajousBurst(w, impactNow.clone().add(0, 1.5, 0), Particle.ENCHANT, 3.5, 60);

                                for (int ring = 0; ring < 12; ring++) {
                                    final int r = ring;
                                    new BukkitRunnable() {
                                        @Override
                                        public void run() {
                                            double rad = 1.5 + r * 1.2;
                                            MathVfx.ringDust(w, impactNow, Color.fromRGB(255, 240, 100), 2.0f - r * 0.1f, 0.1 + r * 0.03, rad, 64);
                                            MathVfx.ringDust(w, impactNow, Color.fromRGB(255, 220, 80), 1.6f - r * 0.08f, 0.05 + r * 0.02, rad * 0.9, 52);
                                            MathVfx.ring(w, impactNow.clone().add(0, 0.05 + r * 0.03, 0), Particle.END_ROD, rad, 56);
                                            MathVfx.ring(w, impactNow.clone().add(0, 0.1 + r * 0.03, 0), Particle.FIREWORK, rad * 0.85, 44);
                                        }
                                    }.runTaskLater(plugin, r);
                                }

                                MathVfx.fibonacciSphere(w, impactNow.clone().add(0, 0.8, 0), Particle.END_ROD, 4.5, 120);
                                MathVfx.fibonacciSphere(w, impactNow.clone().add(0, 1.5, 0), Particle.END_ROD, 3.5, 100);
                                MathVfx.fibonacciSphere(w, impactNow.clone().add(0, 2.0, 0), Particle.FIREWORK, 3.0, 80);
                                MathVfx.doubleHelix(w, impactNow, Particle.END_ROD, 3.0, 5.0, 72);
                                MathVfx.doubleHelix(w, impactNow.clone().add(0, 0.3, 0), Particle.END_ROD, 2.5, 4.5, 64);
                                MathVfx.doubleHelix(w, impactNow.clone().add(0, 0.6, 0), Particle.FIREWORK, 2.0, 4.0, 56);
                                MathVfx.spiralBeamGold(w, impactNow.clone().add(0, 4, 0), new Vector(0, -1, 0), 4.0, 0.15, 0.4, 1.5);

                                w.spawnParticle(Particle.FLASH, impactNow.clone().add(0, 1, 0), 12, 1.0, 1.0, 1.0, 0);
                                w.spawnParticle(Particle.ENCHANT, impactNow, 120, 3.0, 1.5, 3.0, 0.3);
                                w.spawnParticle(Particle.END_ROD, impactNow, 60, 4.0, 2.0, 4.0, 0.1);

                                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 1, true, true, true));
                                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 1, true, true, true));
                                p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 0, true, true, true));

                                w.playSound(impactNow, Sound.ENTITY_GENERIC_EXPLODE, 1.8f, 1.2f);
                                w.playSound(impactNow, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.5f);
                                w.playSound(impactNow, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.8f);
                                w.playSound(impactNow, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 0.8f);
                                w.playSound(impactNow, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.0f, 1.0f);
                            }
                        }.runTaskLater(plugin, 9L);
                    }
                }.runTaskLater(plugin, 6L);
            }
        }.runTaskLater(plugin, 10L);
    }

    private void aegisBloom(Player p) {
        if (!startCd(p, "lightborn_spear:a2", 26_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("lightborn_spear", "« Aegis Bloom »"), Color.fromRGB(255, 225, 135));

        World w = p.getWorld();
        Location center = p.getLocation().add(0, 0.1, 0);
        double radius = 10.0;

        // Self buffs (enhanced)
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 160, 1, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 0, true, true, true));

        // AOE HOLY DAMAGE + KNOCKBACK to enemies
        for (Entity e : w.getNearbyEntities(center, radius, 6, radius)) {
            if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;

            // Holy damage - 20
            le.damage(scaled(20.0), p);

            // Knockback away from player
            Vector away = le.getLocation().toVector().subtract(center.toVector()).normalize();
            if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
            away = away.multiply(2.5).setY(0.6);
            le.setVelocity(away);

            // Debuffs
            le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0, true, true, true));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0, true, true, true));
        }

        // MASSIVE GOLDEN VFX BURST
        Location c = center.clone().add(0, 1, 0);
        MathVfx.ringDust(w, c, Color.fromRGB(255, 255, 200), 2.0f, 0.1, 4.0, 80);
        MathVfx.ringDust(w, c, Color.fromRGB(255, 240, 150), 1.8f, 0.15, 3.5, 72);
        MathVfx.ringDust(w, c, Color.fromRGB(255, 220, 100), 1.5f, 0.2, 3.0, 64);

        for (int ring = 0; ring < 8; ring++) {
            double rad = 2.0 + ring * 0.8;
            MathVfx.ring(w, c.clone().add(0, 0.05 + ring * 0.04, 0), Particle.END_ROD, rad, 48);
            MathVfx.ring(w, c.clone().add(0, 0.08 + ring * 0.04, 0), Particle.FIREWORK, rad * 0.9, 40);
        }

        MathVfx.doubleHelix(w, c, Particle.END_ROD, 3.5, 4.0, 64);
        MathVfx.doubleHelix(w, c.clone().add(0, 0.3, 0), Particle.FIREWORK, 3.0, 3.5, 56);
        MathVfx.fibonacciSphere(w, c.clone().add(0, 0.5, 0), Particle.END_ROD, 3.0, 80);
        MathVfx.fibonacciSphere(w, c.clone().add(0, 1.0, 0), Particle.FIREWORK, 2.5, 60);
        MathVfx.lissajousBurst(w, c.clone().add(0, 1.5, 0), Particle.END_ROD, 3.5, 72);

        w.spawnParticle(Particle.FLASH, c, 8, 1.0, 1.0, 1.0, 0);
        w.spawnParticle(Particle.ENCHANT, c, 60, 3.0, 2.0, 3.0, 0.2);
        w.spawnParticle(Particle.END_ROD, c, 40, 2.5, 1.5, 2.5, 0.05);

        w.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.45f);
        w.playSound(center, Sound.ITEM_TOTEM_USE, 0.6f, 1.2f);
        w.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 1.8f);
        w.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);
    }

    private void kingsOrder(Player p) {
        if (!startCd(p, "excalibur:a1", 35_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("excalibur", "« King's Order »"), Color.fromRGB(175, 225, 255));
        Location center = p.getLocation();
        double radius = 15.0;
        for (Entity e : p.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (e instanceof LivingEntity le && !e.getUniqueId().equals(p.getUniqueId())
                    && le.getLocation().distanceSquared(center) <= radius * radius) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 10, true, true, true));
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0, true, true, true));
            }
        }
        MathVfx.doubleHelix(p.getWorld(), center, Particle.END_ROD, 4.2, 3.8, 180);
        MathVfx.ring(p.getWorld(), center.clone().add(0, 0.15, 0), Particle.ENCHANT, radius, 120);
        MathVfx.ring(p.getWorld(), center.clone().add(0, 0.35, 0), Particle.END_ROD, radius * 0.82, 96);
        MathVfx.ring(p.getWorld(), center.clone().add(0, 1.2, 0), Particle.CRIT, radius * 0.55, 70);
        MathVfx.fibonacciSphere(p.getWorld(), center.clone().add(0, 1.4, 0), Particle.ENCHANT, 4.2, 110);
        for (int i = 0; i < 22; i++) {
            double a = (Math.PI * 2 * i) / 22.0;
            Location spark = center.clone().add(Math.cos(a) * (radius - 0.7), 0.2, Math.sin(a) * (radius - 0.7));
            p.getWorld().spawnParticle(Particle.END_ROD, spark, 3, 0.05, 0.25, 0.05, 0.01);
            p.getWorld().spawnParticle(Particle.ENCHANT, spark.clone().add(0, 0.15, 0), 6, 0.2, 0.25, 0.2, 0.02);
        }
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.35f, 1.8f);

        UUID pid = p.getUniqueId();
        KingsOrderField previous = kingsOrderFields.remove(pid);
        if (previous != null) {
            previous.task.cancel();
        }
        final Location fieldCenter = center.clone();
        final long expiresAt = System.currentTimeMillis() + 5_000L;
        BukkitTask fieldTask = new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!p.isValid() || p.isDead() || System.currentTimeMillis() > expiresAt) {
                    KingsOrderField active = kingsOrderFields.remove(pid);
                    if (active != null) active.task.cancel();
                    cancel();
                    return;
                }
                tick++;
                MathVfx.ring(p.getWorld(), fieldCenter.clone().add(0, 0.15, 0), Particle.ENCHANT, 15.0, 120);
                MathVfx.ring(p.getWorld(), fieldCenter.clone().add(0, 0.35, 0), Particle.END_ROD, 12.2, 96);
                MathVfx.fibonacciSphere(p.getWorld(), fieldCenter.clone().add(0, 1.4, 0), Particle.ENCHANT, 4.2, 100);
                if (tick % 4 == 0) {
                    MathVfx.epicycloidVoidMotes(p.getWorld(), fieldCenter.clone().add(0, 0.25, 0), 7.2, tick * 8, 34);
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
        kingsOrderFields.put(pid, new KingsOrderField(pid, fieldCenter, expiresAt, fieldTask));
        tryTriggerSovereignClash(p, fieldCenter);
    }

    private void tryTriggerSovereignClash(Player kingCaster, Location kingCenter) {
        // Sovereign clash feature disabled after ability rework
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
                World w = tip.getWorld();
                double radius = 3.2;
                double dmg = 12.0; // ~5 hearts at our DAMAGE_SCALE.
                for (Entity e : w.getNearbyEntities(tip, radius, radius, radius)) {
                    if (e instanceof LivingEntity le && !le.getUniqueId().equals(p.getUniqueId())) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 10, true, true, true));
                        le.damage(scaled(dmg), p);
                    }
                }
                MathVfx.ring(w, tip, Particle.SPLASH, 2.6, 62);
                w.spawnParticle(Particle.BUBBLE_POP, tip, 60, 1.2, 0.4, 1.2, 0.12);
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
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 10, true, true, true));
            }
        }
        aoeDamage(base, p, 12.0, 3.2);
        // Ensure slowness also applies to the AoE edge.
        for (Entity e : w.getNearbyEntities(base, 3.2, 3.2, 3.2)) {
            if (e instanceof LivingEntity le && !le.getUniqueId().equals(p.getUniqueId())) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 90, 10, true, true, true));
            }
        }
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

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        darkbornAscentActive.remove(id);
        BukkitTask ascent = darkbornAscentTasks.remove(id);
        if (ascent != null) ascent.cancel();
        KingsOrderField king = kingsOrderFields.remove(id);
        if (king != null) king.task.cancel();
    }

    private String heldWeapon(Player player) {
        WeaponDefinition def = weaponRegistry.fromItem(player.getInventory().getItemInMainHand()).orElse(null);
        return def == null ? null : def.id();
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        lightbornMarks.entrySet().removeIf(e -> e.getValue().expiresAt() < now);
        voidBombMarks.entrySet().removeIf(e -> e.getValue().expiresAt < now || e.getValue().targets.isEmpty());
        kingsOrderFields.entrySet().removeIf(e -> {
            KingsOrderField f = e.getValue();
            if (f.expiresAt > now) return false;
            f.task.cancel();
            return true;
        });
    }
}
