package com.exorias.weapons;

import com.exorias.weapons.command.ExoriasWeaponsCommand;
import com.exorias.weapons.listener.AbilityListener;
import com.exorias.weapons.service.AuraVfxService;
import com.exorias.weapons.service.CooldownService;
import com.exorias.weapons.service.GlowService;
import com.exorias.weapons.service.HudService;
import com.exorias.weapons.service.WeaponGuiService;
import com.exorias.weapons.weapon.WeaponRegistry;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class ExoriasWeaponsPlugin extends JavaPlugin {
    private WeaponRegistry weaponRegistry;

    @Override
    public void onEnable() {
        weaponRegistry = new WeaponRegistry(this);
        weaponRegistry.registerDefaults();
        CooldownService cooldowns = new CooldownService();
        HudService hudService = new HudService(this, weaponRegistry, cooldowns);
        WeaponGuiService guiService = new WeaponGuiService(this, weaponRegistry);
        GlowService glowService = new GlowService(this, weaponRegistry);
        AuraVfxService auraVfxService = new AuraVfxService(this, weaponRegistry);
        hudService.start();
        guiService.register();
        glowService.start();
        auraVfxService.start();

        getServer().getPluginManager().registerEvents(new AbilityListener(this, weaponRegistry, cooldowns, hudService), this);

        PluginCommand command = getCommand("exoriasweapons");
        if (command != null) {
            ExoriasWeaponsCommand executor = new ExoriasWeaponsCommand(weaponRegistry, guiService);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().severe("Command 'exoriasweapons' missing from plugin.yml");
        }

        getLogger().info("ExoriasWeapons enabled.");
    }
}
