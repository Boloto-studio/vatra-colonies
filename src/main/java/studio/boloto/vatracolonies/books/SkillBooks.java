package studio.boloto.vatracolonies.books;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.skills.Skills;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Books that give experience in one skill tree. It counts on the last page, once per player for each book, so one copy
 * can serve a whole server. The texts are in the language file, written by the pack's drafts/skill-books/books.py.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class SkillBooks {
    /** Ten minutes of play: the trees count 3,600 experience a minute. */
    public static final int EXPERIENCE = 36_000;
    public static final int PAGES = 6;
    private static final int PER_TREE = 7;
    private static final String READ = "vatra.books_read";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VatraColonies.MOD_ID);
    private static final Map<String, RegistryObject<Item>> ALL = new LinkedHashMap<>();

    static {
        for (ResourceLocation tree : List.of(Skills.KOZAK, Skills.PLASTUN, Skills.MOLFAR, Skills.HUTSUL, Skills.MAISTER)) {
            for (int i = 1; i <= PER_TREE; i++) {
                String id = tree.getPath() + "_book_" + i;
                ALL.put(id, ITEMS.register(id, () -> new SkillBookItem(id, tree)));
            }
        }
    }

    private SkillBooks() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) ALL.values().forEach(event::accept);
        });
    }

    private static CompoundTag data(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag()); // kept after death
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static List<String> read(Player player) {
        String read = data(player).getString(READ);
        return read.isEmpty() ? List.of() : List.of(read.split(","));
    }

    /** Books this player hasn't read, or every book once they've read them all. */
    static List<Item> wanted(Player player) {
        List<String> read = player == null ? List.of() : read(player);
        List<Item> left = ALL.entrySet().stream().filter(e -> !read.contains(e.getKey())).map(e -> e.getValue().get()).toList();
        return left.isEmpty() ? ALL.values().stream().map(RegistryObject::get).toList() : left;
    }

    /** The player reached the last page. */
    public static void finish(ServerPlayer player, String id) {
        SkillBookItem book = held(player.getMainHandItem(), id);
        if (book == null) book = held(player.getOffhandItem(), id);
        if (book == null || player.isCreative() || player.isSpectator() || player instanceof FakePlayer) return;
        List<String> read = new ArrayList<>(read(player));
        if (read.contains(id)) return;
        read.add(id);
        data(player).putString(READ, String.join(",", read));
        Skills.addExperience(player, book.tree, EXPERIENCE);
        Network.sendTo(player, new Network.BooksRead(read, id));
    }

    private static SkillBookItem held(ItemStack stack, String id) {
        return stack.getItem() instanceof SkillBookItem book && book.id.equals(id) ? book : null;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sendTo(player, new Network.BooksRead(read(player), ""));
    }
}
