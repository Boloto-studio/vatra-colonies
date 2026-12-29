package studio.boloto.vatracolonies.fighting;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** An axe is a tool until its owner turns battle mode on: it chops, but hurts nobody. A sword outside battle mode doesn't hurt anybody either. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Axes {
    private Axes() {}

    public static boolean chops(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ToolActions.AXE_DIG);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof LivingEntity) || event.getTarget() instanceof ArmorStand) return;
        if (player instanceof FakePlayer) return;
        ItemStack held = player.getMainHandItem();
        boolean axe = chops(held);
        if (axe ? !FightConfig.axesNeedBattle() : !FightConfig.weaponsNeedBattle() || !(held.getItem() instanceof SwordItem)) return;
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        if (patch == null || patch.isBattleMode()) return;
        event.setCanceled(true);
        if (axe && player.level().isClientSide()) player.displayClientMessage(Component.translatable("vatracolonies.axe.battle_mode", Component.keybind("key.epicfight.switch_mode")), true);
    }
}
