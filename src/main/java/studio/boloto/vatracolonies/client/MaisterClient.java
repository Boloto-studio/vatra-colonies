package studio.boloto.vatracolonies.client;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.ChatFormatting;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.skills.MaisterEvents;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Tooltips on things only a Maister can make, and Trained Eye. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class MaisterClient {
    private MaisterClient() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        String lock = MaisterEvents.lock(event.getItemStack());
        if (lock != null) event.getToolTip().add(MaisterEvents.needs(lock).withStyle(ChatFormatting.GOLD));
    }

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void onSetup(FMLClientSetupEvent event) {
            if (ModList.get().isLoaded("create")) event.enqueueWork(Goggles::add);
        }
    }

    private static final class Goggles { // only loaded when Create is there
        static void add() {
            GogglesItem.addIsWearingPredicate(player -> SkillAttributes.extra(player, SkillAttributes.TRAINED_EYE) > 0);
        }
    }
}
