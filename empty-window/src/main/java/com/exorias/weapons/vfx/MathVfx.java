package com.exorias.weapons.vfx;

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

    public static void beam(World world, Location start, Vector direction, Particle particle, double length, double step) {
        Vector dir = direction.clone().normalize();
        for (double d = 0.0; d <= length; d += step) {
            world.spawnParticle(particle, start.clone().add(dir.clone().multiply(d)), 2, 0.05, 0.05, 0.05, 0.0);
        }
    }
}
