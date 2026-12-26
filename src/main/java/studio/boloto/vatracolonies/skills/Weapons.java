package studio.boloto.vatracolonies.skills;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.WeaponCategory;

import static yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.*;

/** Which Kozak or Plastun school a weapon belongs to, from Epic Fight's own weapon types. */
public enum Weapons {
    SABRE, SPEAR, TWO_HANDED, AXE_AND_MACE, KNIFE, OTHER;

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> KNIVES =
            net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "tools/knives"));

    public static Weapons of(ItemStack stack) {
        if (stack.isEmpty()) return OTHER;
        CapabilityItem item = EpicFightCapabilities.getItemStackCapability(stack);
        WeaponCategory type = item == null ? null : item.getWeaponCategory();
        // Epic Knights calls its war hammers long swords
        String name = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        if (type == DAGGER || stack.is(KNIVES)) return KNIFE;
        if (type == AXE || type == LONGSWORD && (name.contains("hammer") || name.contains("mace"))) return AXE_AND_MACE;
        if (type == SWORD || type == TACHI || type == UCHIGATANA) return SABRE;
        if (type == SPEAR_TYPE || type == TRIDENT) return SPEAR;
        if (type == LONGSWORD || type == GREATSWORD) return TWO_HANDED;
        return OTHER;
    }

    private static final WeaponCategory SPEAR_TYPE = CapabilityItem.WeaponCategories.SPEAR;

    public static boolean holdsShield(LivingEntity entity) {
        return isShield(entity.getOffhandItem()) || isShield(entity.getMainHandItem());
    }

    private static boolean isShield(ItemStack stack) {
        return stack.getItem() instanceof ShieldItem || stack.canPerformAction(ToolActions.SHIELD_BLOCK);
    }
}
