package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Le cœur de la Noyée : clic droit, et tout ce qui vous poursuit est pris dans la glace quelques secondes. */
public class CoeurGlaceItem extends Item {
    private static final double PORTEE = 14;
    private static final int DUREE = 20 * 6;
    private static final int RECHARGE = 20 * 60;

    public CoeurGlaceItem(Properties proprietes) {
        super(proprietes);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level monde, Player joueur, InteractionHand main) {
        ItemStack pile = joueur.getItemInHand(main);
        if (monde instanceof ServerLevel serveur) {
            for (Monster m : serveur.getEntitiesOfClass(Monster.class, joueur.getBoundingBox().inflate(PORTEE), Monster::isAlive)) {
                if (m instanceof RodeurEntity r) {
                    r.geler(DUREE);
                } else {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DUREE, 9));
                    m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DUREE, 9));
                }
                serveur.sendParticles(ParticleTypes.SNOWFLAKE, m.getX(), m.getY() + 1, m.getZ(), 50, 0.5, 0.9, 0.5, 0.02);
            }
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24;
                serveur.sendParticles(ParticleTypes.SNOWFLAKE, joueur.getX(), joueur.getY() + 0.8, joueur.getZ(), 0, Math.cos(a), 0.05, Math.sin(a), 0.7);
            }
            serveur.playSound(null, joueur.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
            serveur.playSound(null, joueur.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.5F, 0.6F);
        }
        joueur.getCooldowns().addCooldown(this, RECHARGE);
        return InteractionResultHolder.sidedSuccess(pile, monde.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.coeur_glace.desc").withStyle(ChatFormatting.GRAY));
    }
}
