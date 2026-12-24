package fr.guetteur.client;

import fr.guetteur.PereNoelEntity;
import fr.guetteur.Sons;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Musique qui suit le père Noël monstrueux tant qu'il est là : elle enfle à son approche et s'emballe quand il charge. */
final class ThemePereNoel extends AbstractTickableSoundInstance {
    private final PereNoelEntity monstre;

    ThemePereNoel(PereNoelEntity monstre) {
        super(Sons.THEME_PERE_NOEL, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
        this.monstre = monstre;
        this.looping = true;
        this.volume = 0.05F;
        suivre();
    }

    private void suivre() {
        this.x = this.monstre.getX();
        this.y = this.monstre.getEyeY();
        this.z = this.monstre.getZ();
    }

    @Override
    public void tick() {
        if (this.monstre.isRemoved() || !this.monstre.isAlive()) {
            stop();
            return;
        }
        suivre();
        this.volume = Mth.approach(this.volume, 1, 0.025F);
        this.pitch = Mth.approach(this.pitch, this.monstre.enChasse() ? 1.18F : 1, 0.01F);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
