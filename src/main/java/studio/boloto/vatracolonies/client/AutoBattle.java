package studio.boloto.vatracolonies.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.fighting.Axes;
import studio.boloto.vatracolonies.fighting.FightConfig;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.main.EpicFightMod;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.WeaponCategory;

import java.util.Set;

import static yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.*;

/**
 * Battle mode follows what is in the hand. Only a change of slot or item decides, so what the player picks with the key stays
 * until then. Replaces Epic Fight's own lists of items, which miss whatever was added after they were written.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class AutoBattle {
    private static final Set<WeaponCategory> TOOLS = Set.of(NOT_WEAPON, FIST, PICKAXE, SHOVEL, HOE, SHIELD);

    private static LocalPlayer player;
    private static int slot;
    private static Item item;

    private AutoBattle() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        LocalPlayer now = Minecraft.getInstance().player;
        if (now == null) {
            player = null; // don't keep an old world in memory
            return;
        }
        if (now.isSpectator()) return;
        LocalPlayerPatch patch = ClientEngine.getInstance().getPlayerPatch();
        if (patch == null || patch.getOriginal() != now) return;
        ItemStack stack = now.getMainHandItem();
        if (locked(stack) && !patch.isBattleMode()) patch.toBattleMode(true);
        if (!FightConfig.autoBattle()) return;
        if (now == player && now.getInventory().selected == slot && stack.getItem() == item) return;
        player = now;
        slot = now.getInventory().selected;
        item = stack.getItem();

        if (isWeapon(stack)) patch.toBattleMode(true);
        else if (!isMeal(stack)) patch.toMiningMode(true);
    }

    /** A weapon in the hand keeps battle mode on: hitting through a gap from mining mode is too easy. */
    public static boolean locked(ItemStack stack) {
        return FightConfig.weaponsNeedBattle() && isWeapon(stack);
    }

    /** Eating or drinking in the middle of a fight doesn't end it. */
    private static boolean isMeal(ItemStack stack) {
        return stack.getUseAnimation() == UseAnim.EAT || stack.getUseAnimation() == UseAnim.DRINK;
    }

    private static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        // war axes are on this list, axes for wood are not
        if (EpicFightMod.CLIENT_CONFIGS.battleAutoSwitchItems.contains(stack.getItem())) return true;
        if (Axes.chops(stack)) return false;
        if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem) return true;
        CapabilityItem known = EpicFightCapabilities.getItemStackCapability(stack);
        return known != null && !known.isEmpty() && !TOOLS.contains(known.getWeaponCategory());
    }
}
