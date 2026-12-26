package studio.boloto.vatracolonies.client;

import net.minecraft.world.item.CrossbowItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Low Grass and On the Move. The player's own game decides how fast they sneak and walk. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class SkillMovement {
    private SkillMovement() {}

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        float faster = 1;
        if (event.getEntity().isCrouching()) faster += (float) SkillAttributes.extra(event.getEntity(), SkillAttributes.SNEAK_SPEED);
        // right after this the game divides by five while an item is in use
        if (event.getEntity().isUsingItem() && event.getEntity().getUseItem().getItem() instanceof CrossbowItem
                && SkillAttributes.extra(event.getEntity(), SkillAttributes.LOADING_WALK) > 0) faster *= 5;
        event.getInput().forwardImpulse *= faster;
        event.getInput().leftImpulse *= faster;
    }
}
