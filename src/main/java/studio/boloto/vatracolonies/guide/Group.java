package studio.boloto.vatracolonies.guide;

import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraftforge.registries.ForgeRegistries;

/** The bookmarks of the guide. */
enum Group {
    WEAPONS("minecraft:iron_sword", true), ARMOUR("minecraft:iron_chestplate", true), TOOLS("minecraft:iron_pickaxe", true), FOOD("minecraft:bread", true), BUILDING("minecraft:bricks", false),
    HOME("minecraft:barrel", false), MACHINES("create:cogwheel", false), MAGIC("irons_spellbooks:arcane_rune", true), CITY("minecolonies:blockhuttownhall", false), MATERIALS("minecraft:iron_ingot", false);

    private static final Pattern CITY_THINGS = Pattern.compile("blockhut|scepter|supply|scroll|tablet|clipboard|rack|barrel|waypoint|gate|quest|scan|banner|grave|build|colony|citizen"),
            WEAPON = Pattern.compile("sword|spear|dagger|mace$|warhammer|lucern|halberd|_bow$|^bow$|crossbow|glaive|scythe|tachi|katana|sabre|flail|morgenstern|guisarme|ranseur|pike$|estoc|zweihander|claymore|lance$|shield|arrow$|concave|messer|cat_o_|katzbalger|stiletto|lochaber|javelin|trident"),
            ARMOR = Pattern.compile("helmet|chestplate|leggings|boots|cuirass|kettle_hat|bascinet|sallet|barbute|gambeson|brigandine|armet|greaves|sabatons|_robe|hood$|greathelm|_mask$|_shoes|coif|elytra|horse_armor"),
            TOOL = Pattern.compile("pickaxe|_axe$|shovel|_hoe$|knife|shears|fishing_rod|bucket|compass|clock$|wrench|hammer|spyglass|goggles|map$|flint_and|saddle|lead$|backpack|_cart$|_boat$|_raft$"),
            BLOCKS = Pattern.compile("stairs|slab|wall|bricks|planks|log$|wood$|stone|glass|terracotta|concrete|pillar|tile|door|fence|shingle|deepslate|quartz|wool$|window|casing|layered|dirt|sand|gravel|leaves|_block$"),
            HOMELY = Pattern.compile("lantern|torch|bed$|chest|barrel|carpet|banner|candle|painting|lamp|table|chair|cabinet|shelf|sofa|rug|sign$|pot$|furnace|smoker|stove|anvil");

    final boolean showsFound;
    private final ResourceLocation icon;
    private ItemStack shown;

    /** @param showsFound whether things without a recipe are listed too */
    Group(String icon, boolean showsFound) {
        this.icon = new ResourceLocation(icon);
        this.showsFound = showsFound;
    }

    ItemStack icon() {
        if (shown == null) {
            Item item = ForgeRegistries.ITEMS.getValue(icon);
            shown = new ItemStack(item == null ? net.minecraft.world.item.Items.PAPER : item);
        }
        return shown;
    }

    Component title() {
        return Component.translatable("vatracolonies.guide.group." + name().toLowerCase(Locale.ROOT));
    }

    static Group of(ItemStack stack, ResourceLocation id) {
        Item item = stack.getItem();
        String mod = id.getNamespace(), path = id.getPath();
        if (stack.isEdible()) return FOOD;
        if (item instanceof ArmorItem || !(item instanceof BlockItem) && ARMOR.matcher(path).find()) return ARMOUR;
        if (mod.equals("minecolonies") || mod.equals("structurize")) return CITY_THINGS.matcher(path).find() ? CITY : item instanceof BlockItem ? BUILDING : MATERIALS;
        if (!(item instanceof BlockItem)) {
            if (item instanceof SwordItem || item instanceof ProjectileWeaponItem || item instanceof ShieldItem || item instanceof TridentItem) return WEAPONS;
            if (item instanceof DiggerItem) return WEAPON.matcher(path).find() ? WEAPONS : TOOLS;
            if (WEAPON.matcher(path).find() && !path.contains("template") && !path.contains("pattern") && !path.contains("decoration") && !path.contains("mould")) return WEAPONS;
            if (TOOL.matcher(path).find() && !path.contains("template")) return TOOLS;
        }
        if (mod.equals("irons_spellbooks") || (!(item instanceof BlockItem) || mod.equals("minecraft")) && Pattern.compile("enchant|spell|brewing|rune|amulet|wand$|potion|necklace|_ring$").matcher(path).find()) return MAGIC;
        boolean block = item instanceof BlockItem;
        if ((mod.startsWith("create") || mod.equals("vs_eureka") || mod.equals("railways")) && !BLOCKS.matcher(path).find()) return MACHINES;
        if (!block) return MATERIALS;
        if (HOMELY.matcher(path).find() && !path.contains("wall_")) return HOME;
        if (BLOCKS.matcher(path).find()) return BUILDING;
        return ((BlockItem) item).getBlock() instanceof EntityBlock ? HOME : BUILDING;
    }
}
