package studio.boloto.vatracolonies.body;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.List;

/**
 * The slots of a dead body, the same number in the same places on the server and the player's computer whatever the body has. The places
 * belong to the picture (ui-kit/generated/city_v1, body): accessories and armor on the cloth, the bags beside it, the player's satchel below.
 */
public final class BodyMenu extends AbstractContainerMenu {
    /** Where each group of slots starts. The body's bags are four rows. */
    public static final int POCKETS = 36, HOTBAR = 36, ARMOR = 45, OFFHAND = 49, ACCESSORIES = 50, WORN = 12, BODY = ACCESSORIES + WORN;
    public static final int BAGS_X = 88, TAKE_ALL = 0, NEXT_PAGE = 1;
    private static final ResourceLocation[] OUTLINES = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
            InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD};

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, VatraColonies.MOD_ID);
    public static final RegistryObject<MenuType<BodyMenu>> TYPE = MENUS.register("body", () -> IForgeMenuType.create(BodyMenu::new));

    public final String name;
    public final boolean editable;
    private final Container body;
    private final DataSlot page = DataSlot.standalone(), pages = DataSlot.standalone();

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }

    /** On the player's computer: empty until the server sends the items. */
    private BodyMenu(int id, Inventory bag, FriendlyByteBuf buf) {
        this(id, bag, new SimpleContainer(BODY), buf.readBoolean(), buf.readUtf());
    }

    BodyMenu(int id, Inventory bag, Container body, boolean editable, String name) {
        super(TYPE.get(), id);
        this.body = body;
        this.editable = editable;
        this.name = name;
        for (int i = 0; i < POCKETS; i++) addSlot(new Take(i, BAGS_X + 8 + i % 9 * 18, 18 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Take(HOTBAR + i, BAGS_X + 8 + i * 18, 96));
        for (int i = 0; i < 5; i++) addSlot(new Take(ARMOR + i, 65, 18 + i * 18)).setBackground(InventoryMenu.BLOCK_ATLAS, OUTLINES[i]);
        List<Accessories.Place> places = bag.player.level().isClientSide ? Accessories.places(bag.player) : List.of();
        for (int i = 0; i < WORN; i++) {
            Slot slot = addSlot(new Take(ACCESSORIES + i, 9 + i % 3 * 18, 18 + i / 3 * 18));
            if (i < places.size()) slot.setBackground(InventoryMenu.BLOCK_ATLAS, places.get(i).outline());
        }
        for (int i = 0; i < 27; i++) addSlot(new Slot(bag, 9 + i, BAGS_X + 8 + i % 9 * 18, 139 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(bag, i, BAGS_X + 8 + i * 18, 197));
        addDataSlot(page);
        addDataSlot(pages);
        count();
    }

    private void count() {
        if (!(body instanceof BodyPages paged)) return;
        page.set(paged.page());
        pages.set(paged.pages());
    }

    public int page() {
        return page.get();
    }

    public int pages() {
        return Math.max(1, pages.get());
    }

    /** Whether anything is left to take, as far as this page shows. */
    public boolean hasItems() {
        for (int i = 0; i < BODY; i++) if (slots.get(i).hasItem()) return true;
        return pages() > 1;
    }

    /** Sent by the screen's two buttons. The game has already checked that the player can still reach the body. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(body instanceof BodyPages paged) || !player.isAlive()) return false;
        if (button == NEXT_PAGE) {
            paged.nextPage();
            count();
            return true;
        }
        if (button != TAKE_ALL || !editable) return false;
        paged.takeAll(player, this);
        return true;
    }

    /** Moves as much of this stack as fits into the player's bag, and takes it off the stack. */
    void toBag(ItemStack stack) {
        moveItemStackTo(stack, BODY, slots.size(), false);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= BODY || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!moveItemStackTo(stack, BODY, slots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return body.stillValid(player);
    }

    /** Things can be taken from a body, never put into it. */
    private final class Take extends Slot {
        Take(int index, int x, int y) {
            super(body, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return editable;
        }
    }
}
