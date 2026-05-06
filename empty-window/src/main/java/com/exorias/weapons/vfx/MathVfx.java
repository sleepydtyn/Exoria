package com.exorias.weapons.vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

public final class MathVfx {
    private MathVfx() {
    }

    public static void ring(World world, Location center, Particle particle, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double t = (2.0 * Math.PI * i) / points;
            world.spawnParticle(particle, center.clone().add(Math.cos(t) * radius, 0.15, Math.sin(t) * radius), 1, 0, 0, 0, 0);
        }
    }

    /** Horizontal ring of colored dust (good for charge / burst read). */
    public static void ringDust(World world, Location center, Color color, float dustSize, double yOffset, double radius, int points) {
        Particle.DustOptions dust = new Particle.DustOptions(color, dustSize);
        for (int i = 0; i < points; i++) {
            double t = (2.0 * Math.PI * i) / points;
            Location p = center.clone().add(Math.cos(t) * radius, yOffset, Math.sin(t) * radius);
            world.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, dust);
        }
    }

    public static void doubleHelix(World world, Location center, Particle particle, double radius, double height, int points) {
        for (int i = 0; i < points; i++) {
            double n = i / (double) points;
            double theta = n * 8.0 * Math.PI;
            double y = n * height;
            world.spawnParticle(particle, center.clone().add(Math.cos(theta) * radius, y, Math.sin(theta) * radius), 1, 0, 0, 0, 0);
            world.spawnParticle(particle, center.clone().add(Math.cos(theta + Math.PI) * radius, y, Math.sin(theta + Math.PI) * radius), 1, 0, 0, 0, 0);
        }
    }

    public static void lissajousBurst(World world, Location center, Particle particle, double scale, int points) {
        for (int i = 0; i < points; i++) {
            double t = (2.0 * Math.PI * i) / points;
            double x = Math.sin(3 * t + Math.PI / 2.0) * scale;
            double y = Math.sin(2 * t) * (scale * 0.6);
            double z = Math.sin(5 * t) * scale;
            world.spawnParticle(particle, center.clone().add(x, y + 1.0, z), 1, 0, 0, 0, 0);
        }
    }

    public static void fibonacciSphere(World world, Location center, Particle particle, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double phi = Math.acos(1 - 2.0 * (i + 0.5) / points);
            double theta = Math.PI * (1 + Math.sqrt(5)) * i;
            world.spawnParticle(
                    particle,
                    center.clone().add(
                            radius * Math.cos(theta) * Math.sin(phi),
                            radius * Math.cos(phi),
                            radius * Math.sin(theta) * Math.sin(phi)
                    ),
                    1, 0, 0, 0, 0
            );
        }
    }

    /**
     * Straight segment along {@code direction} from {@code start} (inclusive), fixed length.
     * Particles use zero spread so the line reads as a solid beam.
     */
    public static void beam(World world, Location start, Vector direction, Particle particle, double length, double step) {
        Vector dir = direction.clone().normalize();
        for (double d = 0.0; d <= length; d += step) {
            world.spawnParticle(particle, start.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
    }

    /**
     * Darkborn-style void beam: dense colored dust core + accent particles for depth.
     */
    public static void beamVoid(World world, Location start, Vector direction, double length, double spacing) {
        Vector dir = direction.clone().normalize();
        Vector perp = perpendicularUnit(dir);
        Particle.DustOptions core = new Particle.DustOptions(Color.fromRGB(36, 8, 64), 1.15f);
        Particle.DustOptions halo = new Particle.DustOptions(Color.fromRGB(110, 50, 170), 0.65f);
        for (double d = 0.0; d <= length; d += spacing) {
            Location base = start.clone().add(dir.clone().multiply(d));
            world.spawnParticle(Particle.DUST, base, 1, 0, 0, 0, 0, core);
            world.spawnParticle(Particle.DUST, base.clone().add(perp.clone().multiply(0.12)), 1, 0, 0, 0, 0, halo);
            if ((int) (d / spacing) % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, base, 1, 0, 0, 0, 0);
            }
            if ((int) (d / spacing) % 5 == 0) {
                world.spawnParticle(Particle.DRAGON_BREATH, base, 1, 0, 0, 0, 0);
            }
        }
    }

    /**
     * Short energy tether between two points (e.g. caster to target).
     */
    public static void beamBetween(World world, Location from, Location to, Color color, float dustSize, double spacing) {
        Vector diff = to.toVector().subtract(from.toVector());
        double len = diff.length();
        if (len < 0.05) {
            return;
        }
        Vector unit = diff.clone().normalize();
        Particle.DustOptions dust = new Particle.DustOptions(color, dustSize);
        for (double d = 0; d <= len; d += spacing) {
            Location p = from.clone().add(unit.clone().multiply(d));
            world.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, dust);
        }
    }

    /**
     * Gold spiral ribbon along a ray (helix around the cast line).
     */
    public static void spiralBeamGold(World world, Location start, Vector direction, double length, double spacing, double helixRadius, double turnsPerBlock) {
        Vector dir = direction.clone().normalize();
        Vector perp1 = perpendicularUnit(dir);
        Vector perp2 = dir.clone().crossProduct(perp1).normalize();
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 215, 120), 1.05f);
        Particle.DustOptions pale = new Particle.DustOptions(Color.fromRGB(255, 250, 200), 0.55f);
        for (double t = 0; t <= length; t += spacing) {
            double angle = t * turnsPerBlock * Math.PI * 2;
            Vector offset = perp1.clone().multiply(Math.cos(angle) * helixRadius).add(perp2.clone().multiply(Math.sin(angle) * helixRadius));
            Location base = start.clone().add(dir.clone().multiply(t)).add(offset);
            world.spawnParticle(Particle.DUST, base, 1, 0, 0, 0, 0, gold);
            if ((int) (t / spacing) % 2 == 0) {
                world.spawnParticle(Particle.DUST, base.clone().add(offset.clone().multiply(-0.35)), 1, 0, 0, 0, 0, pale);
            }
            if ((int) (t / spacing) % 4 == 0) {
                world.spawnParticle(Particle.END_ROD, base, 1, 0, 0, 0, 0);
            }
        }
    }

    /**
     * Stacked horizontal void rings with rotation + radial wobble (orbit-style read around {@code center}).
     */
    public static void nadirVortexFrame(World world, Location center, double radius, int phaseTick, int layers) {
        Color dark = Color.fromRGB(22, 6, 42);
        Color violet = Color.fromRGB(95, 45, 155);
        Color edge = Color.fromRGB(140, 80, 200);
        double phase = phaseTick * 0.11;
        for (int layer = 0; layer < layers; layer++) {
            double yOff = -0.45 + layer * 0.38 + Math.sin(phaseTick * 0.07 + layer * 0.9) * 0.14;
            int pts = 56 + layer * 10;
            double r = radius * (1.0 - layer * 0.11) + Math.sin(phase * 1.3 + layer) * 0.28;
            double dir = (layer & 1) == 0 ? 1.0 : -1.0;
            for (int i = 0; i < pts; i++) {
                double t = (2.0 * Math.PI * i) / pts + phase * dir;
                double wobble = 0.1 * Math.sin(4 * t + phaseTick * 0.05);
                double x = Math.cos(t) * (r + wobble);
                double z = Math.sin(t) * (r + wobble);
                Location loc = center.clone().add(x, yOff, z);
                int mod = i % 5;
                Particle.DustOptions dust = new Particle.DustOptions(mod == 0 ? edge : (mod == 1 || mod == 2 ? violet : dark), mod == 0 ? 1.05f : 0.85f);
                world.spawnParticle(Particle.DUST, loc, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    /** Epicycloid trace in XZ around {@code center} — extra “math” silhouette for void kits. */
    public static void epicycloidVoidMotes(World world, Location center, double radius, int phaseTick, int samples) {
        Color c = Color.fromRGB(88, 42, 140);
        Particle.DustOptions dust = new Particle.DustOptions(c, 0.85f);
        double R = radius * 0.82;
        double r = radius * 0.24;
        double phase = phaseTick * 0.085;
        for (int k = 0; k < samples; k++) {
            double t = (2.0 * Math.PI * k) / samples + phase;
            double x = (R + r) * Math.cos(t) - r * Math.cos((R + r) / r * t);
            double z = (R + r) * Math.sin(t) - r * Math.sin((R + r) / r * t);
            double y = 0.12 + Math.sin(t * 3 + phase) * 0.1;
            world.spawnParticle(Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0, dust);
        }
    }

    /** Logarithmic spiral dust on the horizontal plane (inward winding). */
    public static void logarithmicSpiralPull(World world, Location center, int arms, int pointsPerArm, int phaseTick) {
        Color deep = Color.fromRGB(35, 12, 58);
        Particle.DustOptions dust = new Particle.DustOptions(deep, 0.75f);
        double b = 0.18;
        double phase = phaseTick * 0.04;
        for (int a = 0; a < arms; a++) {
            double armBase = (2.0 * Math.PI * a) / arms;
            for (int i = 1; i <= pointsPerArm; i++) {
                double theta = armBase + i * 0.35 + phase;
                double rad = 0.35 * Math.exp(b * i);
                if (rad > 9.0) {
                    continue;
                }
                double x = Math.cos(theta) * rad;
                double z = Math.sin(theta) * rad;
                world.spawnParticle(Particle.DUST, center.clone().add(x, 0.08, z), 1, 0, 0, 0, 0, dust);
            }
        }
    }

    /** Standing elliptical hoops (orthogonal to horizontal rings) for a cage-like vortex. */
    public static void verticalVoidHoops(World world, Location center, double radius, int phaseTick, int hoopCount) {
        Color c = Color.fromRGB(70, 30, 110);
        Particle.DustOptions dust = new Particle.DustOptions(c, 0.8f);
        double spin = phaseTick * 0.09;
        for (int h = 0; h < hoopCount; h++) {
            double phi = (Math.PI * h) / (hoopCount + 1) + spin * 0.25;
            int pts = 36;
            for (int i = 0; i < pts; i++) {
                double t = (2.0 * Math.PI * i) / pts;
                double xr = radius * 0.92 * Math.cos(t) * Math.sin(phi);
                double yr = radius * 0.75 * Math.cos(phi) + Math.sin(t + spin) * 0.15;
                double zr = radius * 0.92 * Math.sin(t) * Math.sin(phi);
                world.spawnParticle(Particle.DUST, center.clone().add(xr, yr, zr), 1, 0, 0, 0, 0, dust);
            }
        }
    }

    /**
     * Wide dark “floor vortex”: concentric rings, inward spiral dust, portal rim — for large AoE void blasts.
     */
    public static void largeGroundVoidVortex(World world, Location groundCenter, double maxRadius, int phaseTick) {
        Location b = groundCenter.clone();
        Color ink = Color.fromRGB(12, 4, 28);
        Color deep = Color.fromRGB(32, 10, 58);
        Color violet = Color.fromRGB(88, 40, 145);
        Color edge = Color.fromRGB(135, 75, 195);
        int rings = 7;
        for (int ring = 0; ring < rings; ring++) {
            double t = ring / (double) (rings - 1);
            double r = maxRadius * (0.28 + t * 0.72);
            Color col = ring % 3 == 0 ? edge : (ring % 3 == 1 ? violet : deep);
            ringDust(world, b, col, 0.95f + ring * 0.035f, 0.05 + ring * 0.02, r, 64 + ring * 10);
        }
        ringDust(world, b, ink, 1.4f, 0.1, maxRadius * 0.99, 110);
        double phase = phaseTick * 0.09;
        ring(world, b.clone().add(0, 0.14, 0), Particle.REVERSE_PORTAL, maxRadius * 0.96, 128);
        ring(world, b.clone().add(0, 0.22, 0), Particle.REVERSE_PORTAL, maxRadius * 0.62, 72);
        for (int i = 0; i < 96; i++) {
            double ang = (2.0 * Math.PI * i) / 96 + phase;
            double r = maxRadius * (0.25 + (i % 5) * 0.14);
            Location p = b.clone().add(Math.cos(ang) * r, 0.1 + Math.sin(ang * 3) * 0.06, Math.sin(ang) * r);
            world.spawnParticle(Particle.SQUID_INK, p, 1, 0, 0, 0, 0);
        }
        world.spawnParticle(Particle.SCULK_SOUL, b.clone().add(0, 0.2, 0), (int) (55 + maxRadius * 3),
                maxRadius * 0.48, 0.12, maxRadius * 0.48, 0.015);
        logarithmicSpiralPull(world, b, 10, 30, phaseTick + 11);
        epicycloidVoidMotes(world, b.clone().add(0, 0.1, 0), maxRadius * 0.88, phaseTick, 44);
    }

    /** Outward shock layers + burst accents (call once at detonation). */
    public static void voidShockwaveSet(World world, Location center) {
        for (int wave = 0; wave < 7; wave++) {
            double rad = 1.2 + wave * 1.15;
            Color col = Color.fromRGB(28 + wave * 6, 10 + wave * 3, 48 + wave * 10);
            ringDust(world, center, col, 1.05f + wave * 0.03f, 0.08 * wave, rad, 56 + wave * 8);
        }
        fibonacciSphere(world, center.clone().add(0, 0.7, 0), Particle.DRAGON_BREATH, 3.4, 100);
        lissajousBurst(world, center.clone().add(0, 1.1, 0), Particle.SOUL_FIRE_FLAME, 3.0, 80);
        ring(world, center.clone().add(0, 0.2, 0), Particle.REVERSE_PORTAL, 6.5, 96);
    }

    /**
     * Wide “gold hold-beam” along a direction. Uses a small circle of offsets around the beam axis.
     */
    public static void beamGoldWide(World world, Location start, Vector direction, double length, double spacing, double width, int ringPoints) {
        Vector dir = direction.clone().normalize();
        Vector perp1 = perpendicularUnit(dir);
        Vector perp2 = dir.clone().crossProduct(perp1).normalize();
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(255, 215, 120), 1.1f);
        Particle.DustOptions pale = new Particle.DustOptions(Color.fromRGB(255, 250, 200), 0.65f);

        for (double d = 0.0; d <= length; d += spacing) {
            Location base = start.clone().add(dir.clone().multiply(d));
            // Core
            world.spawnParticle(Particle.DUST, base, 1, 0, 0, 0, 0, gold);
            // Halo thickness
            for (int i = 0; i < ringPoints; i++) {
                double t = (2.0 * Math.PI * i) / ringPoints;
                Vector off = perp1.clone().multiply(Math.cos(t) * width).add(perp2.clone().multiply(Math.sin(t) * width));
                Location p = base.clone().add(off);
                world.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, (i % 2 == 0) ? gold : pale);
            }
            if (((int) (d / spacing)) % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, base, 1, 0, 0, 0, 0);
            }
        }
    }

    /**
     * Black expanding “void bloom” for Darkborn-style bursts.
     * - Outer ring reads like a circle expanding.
     * - Interior uses a parametric spiral (r proportional to t^k, theta proportional to t).
     */
    public static void blackVoidBloom(World world, Location center, double radius, int phaseTick) {
        Color deep = Color.fromRGB(0, 0, 0);
        Color ink = Color.fromRGB(15, 5, 35);
        Color violet = Color.fromRGB(95, 45, 155);

        // Exterior ring
        ringDust(world, center, ink, 1.25f, 0.08, radius, 120);
        ring(world, center.clone().add(0, 0.12, 0), Particle.REVERSE_PORTAL, Math.max(0.8, radius), 90);

        double phase = phaseTick * 0.14;
        // Interior spiral motes
        int samples = 80;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) (samples - 1); // 0..1
            double k = 1.65; // spiral easing (more density near the center)
            double r = radius * Math.pow(t, k);
            double theta = 8.0 * Math.PI * t + phase;
            double x = Math.cos(theta) * r;
            double z = Math.sin(theta) * r;
            double y = 0.04 + Math.sin(theta * 0.5 + phase) * 0.05;
            Color col = (i % 7 == 0) ? violet : deep;
            world.spawnParticle(Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0, new Particle.DustOptions(col, 0.9f));
        }

        // Squid ink “puff”
        int puff = (int) (25 + radius * 3);
        for (int i = 0; i < puff; i++) {
            double a = (2.0 * Math.PI * i) / puff + phase;
            double r = radius * (0.25 + 0.75 * (i / (double) puff));
            double x = Math.cos(a) * r;
            double z = Math.sin(a) * r;
            world.spawnParticle(Particle.SQUID_INK, center.clone().add(x, 0.06 + Math.sin(a * 3) * 0.04, z), 1, 0, 0, 0, 0);
        }
    }

    /**
     * Lightweight version of {@link #blackVoidBloom} for rapid expanding pulses.
     * Keep counts low to avoid server lag.
     */
    public static void blackVoidPulse(World world, Location center, double radius, int phaseTick) {
        Color deep = Color.fromRGB(0, 0, 0);
        Color ink = Color.fromRGB(10, 4, 26);
        Color violet = Color.fromRGB(80, 35, 135);

        ringDust(world, center, ink, 1.1f, 0.06, radius, 56);
        ring(world, center.clone().add(0, 0.1, 0), Particle.REVERSE_PORTAL, Math.max(0.8, radius), 64);

        double phase = phaseTick * 0.17;
        int samples = 44;
        double k = 1.55;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) (samples - 1); // 0..1
            double r = radius * Math.pow(t, k);
            double theta = 7.5 * Math.PI * t + phase;
            double x = Math.cos(theta) * r;
            double z = Math.sin(theta) * r;
            double y = 0.04 + Math.sin(theta * 0.5 + phase) * 0.04;
            Particle.DustOptions dust = new Particle.DustOptions((i % 6 == 0) ? violet : deep, 0.85f);
            world.spawnParticle(Particle.DUST, center.clone().add(x, y, z), 1, 0, 0, 0, 0, dust);
        }

        int puff = Math.max(14, (int) (10 + radius * 2.2));
        for (int i = 0; i < puff; i++) {
            double a = (2.0 * Math.PI * i) / puff + phase;
            double r = radius * (0.2 + 0.8 * (i / (double) puff));
            world.spawnParticle(Particle.SQUID_INK, center.clone().add(Math.cos(a) * r, 0.06, Math.sin(a) * r), 1, 0, 0, 0, 0);
        }
    }

    private static Vector perpendicularUnit(Vector dir) {
        Vector d = dir.clone().normalize();
        Vector reference = Math.abs(d.getY()) < 0.9 ? new Vector(0, 1, 0) : new Vector(1, 0, 0);
        Vector cross = d.clone().crossProduct(reference);
        if (cross.lengthSquared() < 1e-8) {
            cross = d.clone().crossProduct(new Vector(0, 0, 1));
        }
        return cross.normalize();
    }
}
