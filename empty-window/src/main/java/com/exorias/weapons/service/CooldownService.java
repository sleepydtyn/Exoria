package com.exorias.weapons.service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownService {
    private final Map<String, Long> cooldowns = new HashMap<>();

    private String key(UUID playerId, String ability) {
        return playerId + ":" + ability;
    }

    public boolean isOnCooldown(UUID playerId, String ability) {
        return millisLeft(playerId, ability) > 0;
    }

    public long millisLeft(UUID playerId, String ability) {
        Long until = cooldowns.get(key(playerId, ability));
        if (until == null) {
            return 0L;
        }
        return Math.max(0L, until - System.currentTimeMillis());
    }

    public void setCooldown(UUID playerId, String ability, long millis) {
        cooldowns.put(key(playerId, ability), System.currentTimeMillis() + millis);
    }
}
