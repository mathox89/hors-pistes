package fr.guetteur;

import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Le journal d'Élias : s'ouvre comme un livre et contient les pages déjà retrouvées par son lecteur. */
public class JournalItem extends Item {
    public JournalItem(Properties proprietes) {
        super(proprietes);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level monde, Player joueur, InteractionHand main) {
        ItemStack pile = joueur.getItemInHand(main);
        if (joueur instanceof ServerPlayer lecteur) {
            Histoire.ecrireJournal(lecteur, pile);
            lecteur.containerMenu.broadcastChanges();
            lecteur.connection.send(new ClientboundOpenBookPacket(main));
        }
        return InteractionResultHolder.sidedSuccess(pile, monde.isClientSide);
    }
}
