package com.exorias.weapons.listener;

import com.exorias.weapons.weapon.WeaponDefinition;
import com.exorias.weapons.weapon.WeaponRegistry;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CustomWeaponListener implements Listener {
    private final WeaponRegistry weaponRegistry;
    private final Map<UUID, Long> luminousMarks = new HashMap<>();

    public CustomWeaponListener(WeaponRegistry weaponRegistry) {
        this.weaponRegistry = weaponRegistry;
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Entity target = event.getEntity();
        if (!(damager instanceof Player player) || !(target instanceof LivingEntity livingEntity)) {
            return;
        }

        ItemStack weapon = player.getInventory().getItemInMainHand();
        WeaponDefinition definition = weaponRegistry.fromItem(weapon).orElse(null);
        if (definition == null) {
            return;
        }

        String weaponId = definition.id();
        if ("lightborn_spear".equals(weaponId)) {
            UUID targetId = livingEntity.getUniqueId();
            long now = System.currentTimeMillis();
            Long until = luminousMarks.get(targetId);
            if (until != null && until > now) {
                event.setDamage(event.getDamage() * 1.6);
                explosiveBurst(livingEntity.getLocation(), player);
                luminousMarks.remove(targetId);
            } else {
                luminousMarks.put(targetId, now + 30_000L);
                livingEntity.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, true, true, true));
            }
        }
        if ("excalibur".equals(weaponId)) {
            livingEntity.getWorld().strikeLightningEffect(livingEntity.getLocation());
        }
    }

    private void explosiveBurst(Location center, Player owner) {
        center.getWorld().spawnParticle(Particle.END_ROD, center, 80, 1.4, 1.0, 1.4, 0.1);
        center.getWorld().spawnParticle(Particle.FLASH, center, 2, 0.2, 0.2, 0.2, 0.0);
        for (Entity entity : center.getWorld().getNearbyEntities(center, 3.5, 3.5, 3.5)) {
            if (entity instanceof LivingEntity living && !entity.getUniqueId().equals(owner.getUniqueId())) {
                living.damage(7.0, owner);
            }
        }
    }
}
