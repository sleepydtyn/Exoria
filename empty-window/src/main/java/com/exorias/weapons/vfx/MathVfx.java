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
