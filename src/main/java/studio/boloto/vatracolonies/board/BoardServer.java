package studio.boloto.vatracolonies.board;

import io.ejekta.bountiful.bounty.BountyData;
import io.ejekta.bountiful.content.BountyItem;
import io.ejekta.bountiful.content.board.BoardBlockEntity;
import io.ejekta.bountiful.content.gui.BoardScreenHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Handing in a job from the board's own window. Everything here belongs to Bountiful, so this class is only loaded when it's there. */
public final class BoardServer {
    private BoardServer() {}

    /** The player clicked "hand in" on the job in this slot of their bag. */
    public record HandIn(int slot) {}

    public static void handIn(ServerPlayer player, int slot) {
        if (!(player.containerMenu instanceof BoardScreenHandler menu) || !menu.stillValid(player) || slot < 0 || slot >= player.getInventory().items.size()) return;
        ItemStack job = player.getInventory().getItem(slot);
        if (!(job.getItem() instanceof BountyItem) || !(player.level().getBlockEntity(menu.getInventory().getPos()) instanceof BoardBlockEntity board)) return;
        if (((BountyData) BountyData.Companion.get(job)).tryCashIn(player, job)) {
            board.updateCompletedBounties(player);
            board.setChanged();
        }
    }
}
