package studio.boloto.vatracolonies.jewellery;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What Curios asks about a piece of jewellery. */
record WornPiece(Item item, Jewellery.Piece piece) implements ICurioItem {
    static void register(Item item, Jewellery.Piece piece) {
        CuriosApi.registerCurio(item, new WornPiece(item, piece));
    }

    /** Only in its own slot (the general "curio" slot takes anything), and not next to the same piece. */
    @Override
    public boolean canEquip(SlotContext slot, ItemStack stack) {
        if (!slot.identifier().equals(piece.slot())) return false;
        if (slot.entity() == null) return true;
        return CuriosApi.getCuriosInventory(slot.entity()).map(worn -> worn.findCurios(item).stream().allMatch(other ->
                other.slotContext().identifier().equals(slot.identifier()) && other.slotContext().index() == slot.index())).orElse(true);
    }

    /** Curios gives every slot its own fixed UUID, so two rings add up and nothing counts twice. It doesn't save the bonuses, it adds them at login. */
    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext slot, UUID uuid, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> all = LinkedHashMultimap.create();
        for (Jewellery.Bonus bonus : piece.bonuses()) {
            Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation(bonus.attribute()));
            if (attribute != null) all.put(attribute, new AttributeModifier(uuid, "vatracolonies." + piece.id(), bonus.amount(), bonus.operation()));
        }
        return all;
    }

    /** Lines: an empty one, "When worn as ring:", then one for each attribute. Ours replace those. */
    @Override
    public List<Component> getAttributesTooltip(List<Component> lines, ItemStack stack) {
        if (piece.ownText() == 0 || lines.size() < 2) return lines;
        List<Component> own = new ArrayList<>(lines.subList(0, 2));
        for (int i = 1; i <= piece.ownText(); i++) {
            own.add(Component.translatable("vatracolonies.jewellery." + piece.id() + "." + i).withStyle(ChatFormatting.BLUE));
        }
        return own;
    }
}
