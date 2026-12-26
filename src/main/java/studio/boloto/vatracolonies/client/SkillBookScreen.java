package studio.boloto.vatracolonies.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.books.SkillBooks;

import java.util.HashSet;
import java.util.Set;

/** The game's own book screen showing a skill book, which tells the server when the last page is reached. */
public class SkillBookScreen extends BookViewScreen {
    /** The books this player has read, sent by the server. */
    public static final Set<String> READ = new HashSet<>();

    private final String id;
    private int page;

    private SkillBookScreen(String id) {
        super(new BookAccess() {
            @Override
            public int getPageCount() {
                return SkillBooks.PAGES;
            }

            @Override
            public FormattedText getPageRaw(int page) {
                return Component.translatable("vatracolonies.book." + id + "." + (page + 1));
            }
        });
        this.id = id;
    }

    public static void open(String id) {
        Minecraft.getInstance().setScreen(new SkillBookScreen(id));
    }

    @Override
    protected void pageForward() {
        super.pageForward();
        if (page < SkillBooks.PAGES - 1 && ++page == SkillBooks.PAGES - 1) Network.sendToServer(new Network.BookFinished(id));
    }

    @Override
    protected void pageBack() {
        super.pageBack();
        if (page > 0) page--;
    }

    public static void onRead(Network.BooksRead message) {
        READ.clear();
        READ.addAll(message.read());
        if (message.learned().isEmpty()) return;
        String tree = message.learned().substring(0, message.learned().indexOf('_'));
        Minecraft mc = Minecraft.getInstance();
        mc.getToasts().addToast(new Learned(Component.translatable("vatracolonies.book.learned", Component.translatable("vatracolonies.tree." + tree)),
                new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("vatracolonies", message.learned())))));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.4f));
    }

    /** The pop-up in the corner, drawn like the game's advancement one so resource packs change both. */
    private record Learned(Component title, ItemStack book) implements Toast {
        @Override
        public int width() {
            Font font = Minecraft.getInstance().font;
            return Math.max(160, 38 + Math.max(font.width(title), font.width(book.getHoverName())));
        }

        @Override
        public Visibility render(GuiGraphics graphics, ToastComponent toasts, long time) {
            graphics.blitNineSliced(TEXTURE, 0, 0, width(), height(), 4, 160, 32, 0, 0);
            graphics.drawString(toasts.getMinecraft().font, title, 30, 7, 0xFFFF00, false);
            graphics.drawString(toasts.getMinecraft().font, book.getHoverName(), 30, 18, 0xFFFFFF, false);
            graphics.renderFakeItem(book, 8, 8);
            return time >= 5000 * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
        }
    }
}
