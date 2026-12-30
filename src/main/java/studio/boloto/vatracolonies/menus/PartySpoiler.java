package studio.boloto.vatracolonies.menus;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Items;
import studio.boloto.vatracolonies.party.ClientParty;
import studio.boloto.vatracolonies.party.PartyNews;

/** A member of the party started a quest that gives away what this player hasn't played yet. */
public final class PartySpoiler extends MenuScreen {
    private static final int X = 184, Y = 94, WIDE = 272;
    private final PartyNews.Spoiler quest;
    private boolean answered;

    public PartySpoiler(PartyNews.Spoiler quest) {
        super(ScreenSwap.Kind.PARTY, PartyBook.say("spoiler", quest.by()), null);
        this.quest = quest;
    }

    @Override
    protected void build() {
        addRenderableWidget(new TextButton(X, Y + 148, 128, PartyBook.say("spoiler.join"), () -> answer("help")).red(true));
        addRenderableWidget(new TextButton(X + 144, Y + 148, 128, PartyBook.say("spoiler.skip"), this::onClose));
    }

    private void answer(String what) {
        answered = true;
        ClientParty.act(what, quest.quest());
        minecraft.setScreen(null);
    }

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xA8140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Art.panel(g, Book.LEATHER, X - 24, Y - 24, WIDE + 48, 220);
        Art.panel(g, Art.PAPER, X - 12, Y - 12, WIDE + 24, 196);
        g.flush();
        Book.title(g, title.getString(), X, Y - 2, WIDE);
        Book.divider(g, X, Y + 18, WIDE);
        Art.text(g, Art.shorten(quest.title(), WIDE), X, Y + 34, Book.RED, 0);
        if (!quest.line().isEmpty()) Art.text(g, Art.shorten(PartyBook.say("spoiler.line", quest.line()).getString(), WIDE), X, Y + 46, Book.SOFT, 0);
        Book.item(Items.WRITABLE_BOOK).draw(g, X, Y + 66);
        Book.words(g, font.split(quest.missing() == 1 ? PartyBook.say("spoiler.one") : PartyBook.say("spoiler.some", quest.missing()), WIDE - 26), X + 26, Y + 64, Book.INK);
        Book.divider(g, X, Y + 96, WIDE);
        Book.words(g, font.split(PartyBook.say("spoiler.what"), WIDE), X, Y + 110, Book.SOFT);
    }

    @Override
    public void onClose() {
        if (!answered) answer("skip");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
