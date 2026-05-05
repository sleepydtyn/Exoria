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
    private final Map<UUID, BukkitTask> tyrantsOrderTasks = new HashMap<>();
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
            case "voidbreaker" -> voidPull(player);
            case "darkborn_spear" -> tyrantsOrder(player);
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

    private void voidPull(Player p) {
        // Get target via beam trace
        LivingEntity target = traceBeamLiving(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 14.0);
        if (target == null) return;
        if (!startCd(p, "voidbreaker:a1", 16_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("voidbreaker", "« Void Pull »"), Color.fromRGB(140, 110, 230));

        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double len = Math.min(14.0, eye.distance(target.getEyeLocation()));

        // Initial tether VFX
        MathVfx.beamVoid(w, eye, dir, len, 0.22);
        MathVfx.beamBetween(w, eye, target.getEyeLocation(), Color.fromRGB(88, 44, 150), 0.95f, 0.18);
        MathVfx.ringDust(w, target.getLocation().clone().add(0, 0.6, 0), Color.fromRGB(160, 95, 255), 1.2f, 0.08, 1.8, 72);

        // Dramatic initial sound
        w.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f);
        p.playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.8f, 0.6f);

        // PHASE 1: INTENSE PULL (1 second duration)
        final int[] tick = {0};

        BukkitTask pullTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!target.isValid() || target.isDead() || tick[0] >= 20) {
                    cancel();
                    return;
                }

                // Calculate direction to caster
                Vector toCaster = p.getLocation().toVector().subtract(target.getLocation().toVector()).normalize();
                double dist = target.getLocation().distance(p.getLocation());

                // Stronger pull when further away
                double pullStrength = Math.min(2.5, 0.8 + dist * 0.15);

                // Apply velocity toward caster
                Vector pull = toCaster.multiply(pullStrength).setY(0.12);
                target.setVelocity(pull);

                // Initial damage on first tick
                if (tick[0] == 0) {
                    target.damage(scaled(8.0), p);

                    // 200 SHIELD DAMAGE on initial pull (massive shield damage)
                    if (target instanceof Player victim && victim.isBlocking()) {
                        damageShieldDurability(victim, 200);
                        victim.playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 1.0f);
                    }
                }

                // Continuous VFX during pull
                if (tick[0] % 4 == 0) {
                    MathVfx.ringDust(w, target.getLocation().clone().add(0, 0.8, 0), Color.fromRGB(160, 80, 255), 1.0f, 0.05, 1.4, 28);
                    w.spawnParticle(Particle.PORTAL, target.getLocation().add(0, 1, 0), 6, 0.3, 0.3, 0.3, 0.15);
                    w.spawnParticle(Particle.DRAGON_BREATH, target.getLocation().add(0, 0.5, 0), 3, 0.2, 0.2, 0.2, 0.05);
                }

                // Pulsing tether sound
                if (tick[0] % 5 == 0) {
                    w.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 0.6f, 0.4f + tick[0] * 0.02f);
                }

                tick[0]++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        // PHASE 2: EXPLOSIVE REPULSION (after pull completes)
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!target.isValid() || target.isDead()) return;

                // Calculate push direction (away from player)
                Vector pushDir = target.getLocation().toVector().subtract(p.getLocation().toVector()).normalize();
                if (pushDir.lengthSquared() < 0.01) {
                    pushDir = p.getLocation().getDirection().normalize();
                }

                // MASSIVE push away
                Vector push = pushDir.multiply(3.5).setY(1.0);
                target.setVelocity(push);

                // Heavy damage on push
                target.damage(scaled(10.0), p);

                // Additional shield damage on push if still blocking (200 more = 400 total potential)
                if (target instanceof Player victim && victim.isBlocking()) {
                    damageShieldDurability(victim, 200);
                    victim.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 120, 2, true, true, true));
                }

                // MASSIVE explosion VFX
                MathVfx.voidShockwaveSet(w, target.getLocation());
                MathVfx.blackVoidBloom(w, target.getLocation(), 4.0, 0);
                MathVfx.doubleHelix(w, target.getLocation().clone().add(0, 0.3, 0), Particle.PORTAL, 1.8, 2.8, 56);
                MathVfx.fibonacciSphere(w, target.getLocation().clone().add(0, 1.0, 0), Particle.SQUID_INK, 2.5, 80);
                MathVfx.ringDust(w, target.getLocation().clone().add(0, 0.8, 0), Color.fromRGB(120, 60, 220), 1.6f, 0.12, 3.0, 48);

                w.spawnParticle(Particle.DRAGON_BREATH, target.getLocation().add(0, 1, 0), 50, 0.8, 0.8, 0.8, 0.1);
                w.spawnParticle(Particle.SQUID_INK, target.getLocation().add(0, 1, 0), 30, 0.6, 0.6, 0.6, 0.15);
                w.spawnParticle(Particle.FLASH, target.getLocation().clone().add(0, 1.0, 0), 3, 0.3, 0.3, 0.3, 0);

                // Epic explosion sounds
                w.playSound(target.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
                w.playSound(target.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 1.0f);
                w.playSound(target.getLocation(), Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.0f, 0.6f);
            }
        }.runTaskLater(plugin, 22L); // Slightly after pull completes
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

    private void tyrantsOrder(Player p) {
        if (!startCd(p, "darkborn_spear:a1", 18_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Tyrant's Order »"), Color.fromRGB(0, 0, 0));

        UUID pid = p.getUniqueId();
        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 0.1, 0);
        double radius = 18.0;

        // Play GLOBAL dramatic descending sound (all players hear it)
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.5f);
        }

        // DRAMATIC CHARGE-UP (3 seconds)
        // Phase 1: Dark energy gathering
        for (int i = 0; i < 30; i++) {
            final int step = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    double progress = step / 30.0;
                    double r = radius * (1.0 - progress * 0.7);

                    // Spiral energy gathering
                    MathVfx.logarithmicSpiralPull(w, center, 8, 20, step * 8);
                    MathVfx.ringDust(w, center, Color.fromRGB(10 + step, 0, 15 + step), 1.3f, 0.1, r, 60);
                    MathVfx.ring(w, center.clone().add(0, 0.1 + step * 0.02, 0), Particle.SQUID_INK, r * 0.8, 48);

                    // Dark particles being absorbed
                    if (step % 3 == 0) {
                        for (int j = 0; j < 12; j++) {
                            double angle = (Math.PI * 2 * j) / 12 + step * 0.3;
                            double dist = r * (0.5 + Math.random() * 0.5);
                            Location particleLoc = center.clone().add(Math.cos(angle) * dist, 0.3 + Math.random() * 0.5, Math.sin(angle) * dist);
                            Vector toCenter = center.toVector().subtract(particleLoc.toVector()).normalize().multiply(0.3);
                            w.spawnParticle(Particle.DRAGON_BREATH, particleLoc, 0, toCenter.getX(), toCenter.getY(), toCenter.getZ(), 1);
                        }
                    }

                    // Pulsing sound getting lower pitch
                    if (step % 6 == 0) {
                        float pitch = 0.8f - (step * 0.015f);
                        w.playSound(center, Sound.BLOCK_PORTAL_AMBIENT, 0.6f, Math.max(0.3f, pitch));
                    }
                }
            }.runTaskLater(plugin, i * 2L);
        }

        // Phase 2: THE RELEASE - All enemies affected, darkness applied
        new BukkitRunnable() {
            @Override
            public void run() {
                // Find all enemies in range
                List<LivingEntity> affected = new ArrayList<>();
                for (Entity e : w.getNearbyEntities(center, radius, 6, radius)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;
                    affected.add(le);

                    // Apply Darkness to ALL affected
                    le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 300, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 8, true, true, true));

                    // Knockback outward
                    Vector away = le.getLocation().toVector().subtract(center.toVector()).normalize();
                    if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
                    away = away.multiply(2.0).setY(0.4);
                    le.setVelocity(away);
                }

                // Choose ONE target to teleport to (closest or random)
                LivingEntity target = null;
                if (!affected.isEmpty()) {
                    // Find closest target
                    double closestDist = Double.MAX_VALUE;
                    for (LivingEntity le : affected) {
                        double dist = le.getLocation().distanceSquared(center);
                        if (dist < closestDist) {
                            closestDist = dist;
                            target = le;
                        }
                    }
                }

                if (target != null) {
                    // FREEZE the target (longer stun)
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 20, true, true, true));
                    target.setFreezeTicks(200);

                    // Teleport BEHIND the target
                    Location targetLoc = target.getLocation();
                    Vector targetDir = targetLoc.getDirection().normalize();
                    Location behind = targetLoc.clone().subtract(targetDir.multiply(2.2)).add(0, 0.1, 0);
                    behind.setYaw(targetLoc.getYaw() + 180);
                    behind.setPitch(0);

                    // Dramatic teleport VFX at destination
                    MathVfx.voidShockwaveSet(w, behind);
                    MathVfx.fibonacciSphere(w, behind.clone().add(0, 1.0, 0), Particle.SQUID_INK, 3.5, 100);
                    MathVfx.doubleHelix(w, behind, Particle.DRAGON_BREATH, 2.0, 3.0, 60);

                    // GLOBAL dramatic descending sound on teleport
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        online.playSound(online.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1.2f, 0.3f);
                        online.playSound(online.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.2f);
                    }

                    // Teleport the player
                    p.teleport(behind);

                    // Damage the frozen target
                    target.damage(scaled(15.0), p);

                    // VFX on target after teleport
                    MathVfx.ringDust(w, targetLoc, Color.fromRGB(50, 20, 80), 1.5f, 0.1, 2.5, 56);
                    w.spawnParticle(Particle.FLASH, targetLoc.clone().add(0, 1.0, 0), 5, 0.3, 0.3, 0.3, 0);
                }

                // Massive release VFX regardless of teleport
                MathVfx.largeGroundVoidVortex(w, center, radius, 0);
                MathVfx.blackVoidBloom(w, center, radius, 0);
                MathVfx.fibonacciSphere(w, center.clone().add(0, 1.5, 0), Particle.SQUID_INK, 4.5, 120);
                w.spawnParticle(Particle.FLASH, center.clone().add(0, 1.0, 0), 10, 1.0, 1.0, 1.0, 0);
            }
        }.runTaskLater(plugin, 60L); // 3 second charge up
    }

    /**
     * VOID ZENITH - Dramatic black hole collapse
     * 60s cooldown, 15 damage, massive VFX
     */
    private void voidZenith(Player p) {
        UUID pid = p.getUniqueId();
        if (!startCd(p, "darkborn_spear:a2", 60_000L)) return;
        abilityActivate(p, WeaponDefinition.themedSpan("darkborn_spear", "« Void Zenith »"), Color.fromRGB(0, 0, 0));

        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 0.1, 0);
        double radius = 15.0;

        // PHASE 1: Dramatic charge-up (3 seconds of buildup)
        w.playSound(center, Sound.ENTITY_WITHER_SPAWN, 0.6f, 0.3f);

        // Charging rings that spiral inward
        for (int i = 0; i < 15; i++) {
            final int step = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    double r = radius * (1.0 - step / 15.0);
                    MathVfx.ringDust(w, center, Color.fromRGB(10 + step * 2, 0, 20 + step * 3), 1.2f, 0.1, r, 60);
                    MathVfx.ring(w, center.clone().add(0, 0.05 * step, 0), Particle.REVERSE_PORTAL, r, 48);

                    // Spiral pull effect
                    MathVfx.logarithmicSpiralPull(w, center, 6, 24, step * 5);

                    // Sound buildup
                    if (step % 3 == 0) {
                        w.playSound(center, Sound.BLOCK_PORTAL_AMBIENT, 0.4f + step * 0.03f, 0.5f - step * 0.02f);
                    }
                }
            }.runTaskLater(plugin, i * 4L);
        }

        // PHASE 2: The Collapse (pull everything in)
        new BukkitRunnable() {
            @Override
            public void run() {
                w.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.0f, 0.4f);

                // Massive pull
                for (Entity e : w.getNearbyEntities(center, radius * 1.5, 8, radius * 1.5)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;

                    Vector toCenter = center.toVector().subtract(le.getLocation().toVector()).normalize().multiply(2.5).setY(0.3);
                    le.setVelocity(le.getVelocity().add(toCenter));
                }

                // Vortex VFX
                MathVfx.largeGroundVoidVortex(w, center, radius, 0);
                MathVfx.nadirVortexFrame(w, center, radius * 0.8, 0, 5);
                MathVfx.epicycloidVoidMotes(w, center, radius * 0.7, 0, 60);
            }
        }.runTaskLater(plugin, 60L);

        // PHASE 3: The Explosion (push everything out with massive damage)
        new BukkitRunnable() {
            @Override
            public void run() {
                Location blastCenter = p.getLocation().clone().add(0, 0.1, 0);

                // Epic explosion sounds
                w.playSound(blastCenter, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.5f);
                w.playSound(blastCenter, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.5f, 0.6f);
                w.playSound(blastCenter, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.3f, 0.4f);
                w.playSound(blastCenter, Sound.BLOCK_END_PORTAL_SPAWN, 1.0f, 0.3f);

                // ALL THE VFX - massive explosion
                MathVfx.voidShockwaveSet(w, blastCenter);
                MathVfx.blackVoidBloom(w, blastCenter, radius, 0);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.5, 0), Particle.SQUID_INK, 5.0, 150);
                MathVfx.fibonacciSphere(w, blastCenter.clone().add(0, 1.5, 0), Particle.DRAGON_BREATH, 4.0, 100);

                // Double helix rising
                MathVfx.doubleHelix(w, blastCenter, Particle.SQUID_INK, 3.0, 6.0, 80);
                MathVfx.doubleHelix(w, blastCenter.clone().add(0, 0.5, 0), Particle.REVERSE_PORTAL, 2.5, 5.0, 60);

                // Expanding rings with delay
                for (int ring = 0; ring < 10; ring++) {
                    final int rStep = ring;
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            double r = 2.0 + rStep * 1.5;
                            if (r > radius * 1.2) return;
                            MathVfx.ringDust(w, blastCenter, Color.fromRGB(0, 0, 0), 1.6f, 0.05, r, 80);
                            MathVfx.ringDust(w, blastCenter.clone().add(0, 0.1, 0), Color.fromRGB(30, 10, 50), 1.0f, 0.1, r * 0.9, 64);
                            MathVfx.ring(w, blastCenter.clone().add(0, 0.05, 0), Particle.SQUID_INK, r, 72);
                        }
                    }.runTaskLater(plugin, rStep * 2L);
                }

                // Damage and effects on ALL enemies in radius
                for (Entity e : w.getNearbyEntities(blastCenter, radius * 1.2, 6, radius * 1.2)) {
                    if (!(e instanceof LivingEntity le) || le.getUniqueId().equals(pid)) continue;

                    // Massive push away
                    Vector away = le.getLocation().toVector().subtract(blastCenter.toVector()).normalize();
                    if (away.lengthSquared() < 0.01) away = new Vector(0, 0, 1);
                    away = away.multiply(3.5).setY(1.2);
                    le.setVelocity(away);

                    // 15 DAMAGE (scaled)
                    le.damage(scaled(15.0), p);

                    // Darkness + Slow Falling for 10 seconds
                    le.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 200, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 200, 0, true, true, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1, true, true, true));
                }

                // Final flash
                w.spawnParticle(Particle.FLASH, blastCenter.clone().add(0, 1.0, 0), 10, 1.0, 1.0, 1.0, 0);
            }
        }.runTaskLater(plugin, 80L); // 4 second total buildup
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
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 1, true, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1, true, true, true));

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
        if (!startCd(p, "lightborn_spear:a1", 14_000L)) return;
        World world = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double maxLen = 20.0;
        double len = Math.min(maxLen, resolveBeamBlockLength(eye, dir, maxLen));
        len = Math.max(3.0, len);

        abilityActivate(p, WeaponDefinition.themedSpan("lightborn_spear", "« Gilded Comet »"), Color.fromRGB(255, 215, 115));

        // Wide gold beam with multiple rings for thickness
        double width = 1.8;
        MathVfx.beamGoldWide(world, eye, dir, len, 0.25, width, 6);
        MathVfx.beamBetween(world, eye, eye.clone().add(dir.clone().multiply(len)), Color.fromRGB(255, 240, 150), 1.4f, 0.2);

        // Secondary beams for wider coverage
        Vector perp = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize().multiply(0.6);
        MathVfx.beamBetween(world, eye.clone().add(perp), eye.clone().add(dir.clone().multiply(len * 0.95)).add(perp), Color.fromRGB(255, 200, 100), 1.0f, 0.3);
        MathVfx.beamBetween(world, eye.clone().subtract(perp), eye.clone().add(dir.clone().multiply(len * 0.95)).subtract(perp), Color.fromRGB(255, 200, 100), 1.0f, 0.3);

        // Impact + damage: apply to entities close to the beam line (wider radius)
        Vector startVec = eye.toVector();
        double damageRadius = 2.5;
        for (Entity ent : world.getNearbyEntities(eye, len, 5, 5)) {
            if (!(ent instanceof LivingEntity le) || le.getUniqueId().equals(p.getUniqueId())) continue;
            Vector to = le.getLocation().add(0, 0.9, 0).toVector().subtract(startVec);
            double proj = to.dot(dir);
            if (proj < 0 || proj > len) continue;
            Vector closest = startVec.clone().add(dir.clone().multiply(proj));
            double distSq = le.getLocation().toVector().distanceSquared(closest);
            if (distSq > damageRadius * damageRadius) continue;

            le.damage(scaled(16.0), p);
            le.setVelocity(dir.clone().multiply(0.9).setY(0.35));
            le.getWorld().spawnParticle(Particle.END_ROD, le.getLocation().add(0, 1, 0), 22, 0.4, 0.4, 0.4, 0.05);
        }

        Location end = eye.clone().add(dir.clone().multiply(len));
        MathVfx.ringDust(world, end.clone().add(0, 0.1, 0), Color.fromRGB(255, 220, 100), 1.6f, 0.1, 3.0, 64);
        MathVfx.fibonacciSphere(world, end.clone().add(0, 0.8, 0), Particle.END_ROD, 2.2, 80);
        world.spawnParticle(Particle.FLASH, end.clone().add(0, 0.2, 0), 4, 0.3, 0.3, 0.3, 0);
        world.spawnParticle(Particle.ENCHANT, end.clone(), 50, 1.5, 1.0, 1.5, 0.1);
        world.playSound(end, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 1.0f);
        world.playSound(end, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.2f);
        world.playSound(end, Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.5f);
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
        double radius = 15.0;
        for (UUID tyrantId : new HashSet<>(tyrantsOrderTasks.keySet())) {
            if (tyrantId.equals(kingCaster.getUniqueId())) {
                continue;
            }
            Entity tyrantEntity = Bukkit.getEntity(tyrantId);
            if (!(tyrantEntity instanceof Player tyrant) || !tyrant.isValid() || tyrant.isDead()) {
                continue;
            }
            Location tyrantCenter = tyrant.getLocation();
            if (tyrantCenter.distanceSquared(kingCenter) > Math.pow(radius * 2.0, 2)) {
                continue;
            }
            triggerSovereignClash(kingCaster, kingCenter, tyrant, tyrantCenter);
            break;
        }
    }

    private void tryTriggerSovereignClashFromTyrant(Player tyrantCaster, Location tyrantCenter) {
        double radius = 15.0;
        for (KingsOrderField field : new HashSet<>(kingsOrderFields.values())) {
            if (field.owner.equals(tyrantCaster.getUniqueId())) {
                continue;
            }
            if (field.expiresAt < System.currentTimeMillis()) {
                continue;
            }
            Entity kingEnt = Bukkit.getEntity(field.owner);
            if (!(kingEnt instanceof Player kingCaster) || !kingCaster.isValid() || kingCaster.isDead()) {
                continue;
            }
            if (tyrantCenter.distanceSquared(field.center) > Math.pow(radius * 2.0, 2)) {
                continue;
            }
            triggerSovereignClash(kingCaster, field.center, tyrantCaster, tyrantCenter);
            break;
        }
    }

    private void triggerSovereignClash(Player kingCaster, Location kingCenter, Player tyrantCaster, Location tyrantCenter) {
        UUID kingId = kingCaster.getUniqueId();
        UUID tyrantId = tyrantCaster.getUniqueId();

        BukkitTask tyrantTask = tyrantsOrderTasks.remove(tyrantId);
        if (tyrantTask != null) tyrantTask.cancel();

        KingsOrderField kf = kingsOrderFields.remove(kingId);
        if (kf != null) kf.task.cancel();

        Location clash = kingCenter.clone().add(tyrantCenter).multiply(0.5);
        World w = clash.getWorld();
        MathVfx.largeGroundVoidVortex(w, clash, 15.0, 0);
        MathVfx.ringDust(w, clash, Color.fromRGB(240, 248, 255), 1.3f, 0.18, 15.0, 140);
        MathVfx.ringDust(w, clash, Color.fromRGB(12, 12, 12), 1.25f, 0.08, 14.2, 140);
        MathVfx.nadirVortexFrame(w, clash.clone().add(0, 0.18, 0), 13.5, 14, 6);
        MathVfx.fibonacciSphere(w, clash.clone().add(0, 1.6, 0), Particle.END_ROD, 4.8, 120);
        MathVfx.fibonacciSphere(w, clash.clone().add(0, 1.0, 0), Particle.SQUID_INK, 4.8, 120);
        w.spawnParticle(Particle.FLASH, clash.clone().add(0, 1.1, 0), 3, 0.4, 0.4, 0.4, 0);

        Vector kPush = kingCaster.getLocation().toVector().subtract(clash.toVector());
        if (kPush.lengthSquared() < 1e-6) kPush = new Vector(1, 0, 0);
        Vector tPush = tyrantCaster.getLocation().toVector().subtract(clash.toVector());
        if (tPush.lengthSquared() < 1e-6) tPush = new Vector(-1, 0, 0);
        kingCaster.setVelocity(kPush.normalize().multiply(0.8).setY(0.26));
        tyrantCaster.setVelocity(tPush.normalize().multiply(0.8).setY(0.26));
        kingCaster.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 34, 1, true, true, true));
        tyrantCaster.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 34, 1, true, true, true));
        kingCaster.playSound(clash, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.6f);
        tyrantCaster.playSound(clash, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.6f);
        w.playSound(clash, Sound.BLOCK_BEACON_DEACTIVATE, 0.75f, 0.55f);
        w.playSound(clash, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.8f, 0.6f);
        hud.pingAbility(kingCaster, WeaponDefinition.themedSpan("excalibur", "« Clash »"));
        hud.pingAbility(tyrantCaster, WeaponDefinition.themedSpan("darkborn_spear", "« Clash »"));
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
        BukkitTask tyrant = tyrantsOrderTasks.remove(id);
        if (tyrant != null) tyrant.cancel();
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
