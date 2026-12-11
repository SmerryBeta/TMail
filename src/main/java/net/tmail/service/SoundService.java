package net.tmail.service;

import net.tmail.config.SoundSettings;
import org.bukkit.entity.Player;

public final class SoundService {
    private final SoundSettings sounds;

    public SoundService(SoundSettings sounds) {
        this.sounds = sounds;
    }

    public void play(Player player, String key) {
        sounds.play(player, key);
    }
}
