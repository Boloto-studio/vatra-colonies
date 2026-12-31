package studio.boloto.vatracolonies.body;

import net.minecraft.world.entity.player.Player;

/** What the server's side of a body can do besides holding items. Apart from {@link BodyItems}, so that the menu loads without the corpse mod. */
interface BodyPages {
    int page();

    int pages();

    void nextPage();

    void takeAll(Player player, BodyMenu menu);
}
