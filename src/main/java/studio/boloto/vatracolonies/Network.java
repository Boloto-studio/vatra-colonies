package studio.boloto.vatracolonies;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import sereneseasons.api.season.Season;
import studio.boloto.vatracolonies.books.SkillBooks;
import studio.boloto.vatracolonies.client.SkillBookScreen;
import studio.boloto.vatracolonies.client.TitleNames;
import studio.boloto.vatracolonies.skills.Titles;
import studio.boloto.vatracolonies.story.Storylines;
import net.minecraftforge.fml.ModList;
import studio.boloto.vatracolonies.board.BoardServer;
import studio.boloto.vatracolonies.tavern.Evenings;
import studio.boloto.vatracolonies.tavern.TavernSongs;

import java.util.List;
import java.util.Optional;
import studio.boloto.vatracolonies.guide.GridFill;
import studio.boloto.vatracolonies.music.BattleNews;
import studio.boloto.vatracolonies.music.BattleWatch;
import studio.boloto.vatracolonies.party.ClientParty;
import studio.boloto.vatracolonies.party.Parties;
import studio.boloto.vatracolonies.party.PartyNews;
import studio.boloto.vatracolonies.guide.Locks;
import studio.boloto.vatracolonies.skills.MaisterEvents;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Messages between client and server, from the field menu, skill books and the pause menu. The server checks everything again. */
public final class Network {
    private static final String VERSION = "10";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VatraColonies.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record SetSeasonSeed(int colony, BlockPos field, Season season, ItemStack seed) {}

    public record SetClearing(int colony, BlockPos field, boolean clear) {}

    /** The player reached the last page of a skill book. */
    public record BookFinished(String book) {}

    /** To the client: every book the player has read, and the one just finished ("" if none). */
    public record BooksRead(List<String> read, String learned) {}

    /** To the client: the short names of the titles the player has earned, and the one shown now, or "none". */
    public record TitleList(List<String> earned, String chosen, String look) {}

    /** The player picked a title in the pause menu. */
    public record ChooseTitle(String title) {}

    /** Put a recipe into the crafting grid, as if the player had moved everything there by hand. */
    public record FillGrid(ResourceLocation recipe, int times) {}

    /** The crafting guide asks which locked recipes the player may make. */
    public record AskLocks() {}

    public record OpenLocks(List<String> skills) {}

    /** To the client: how the world's story quests belong together, as in its storylines.json, or nothing. */
    public record StoryOrder(String json) {}

    /** The rider wants a burst from the mount. */
    public record AskBoost() {}

    /** To the client: a mount's stamina, and how many ticks the burst lasts that begins now, or 0. */
    public record MountBreath(int mount, float left, float most, int burst) {}

    private Network() {}

    static void register() {
        CHANNEL.registerMessage(20, AskBoost.class, (m, buf) -> {}, buf -> new AskBoost(), (m, ctx) -> {
            ServerPlayer player = ctx.get().getSender();
            ctx.get().enqueueWork(() -> {
                if (player != null) studio.boloto.vatracolonies.mounts.MountBoost.asked(player);
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        toClient(21, MountBreath.class, (m, buf) -> {
            buf.writeVarInt(m.mount());
            buf.writeFloat(m.left());
            buf.writeFloat(m.most());
            buf.writeVarInt(m.burst());
        }, buf -> new MountBreath(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt()), m -> studio.boloto.vatracolonies.mounts.MountKeys.received(m));
        CHANNEL.registerMessage(0, SetSeasonSeed.class, Network::writeSeed,
                buf -> new SetSeasonSeed(buf.readVarInt(), buf.readBlockPos(), buf.readEnum(Season.class), buf.readItem()),
                (m, ctx) -> onServer(ctx, m.colony(), m.field(), plan -> {
                    if (SeasonalFarming.isPlantable(m.seed())) plan.setSeed(m.season(), m.seed());
                }), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SetClearing.class, Network::writeClearing,
                buf -> new SetClearing(buf.readVarInt(), buf.readBlockPos(), buf.readBoolean()),
                (m, ctx) -> onServer(ctx, m.colony(), m.field(), plan -> plan.setClearOutOfSeason(m.clear())),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, BookFinished.class, (m, buf) -> buf.writeUtf(m.book(), 64), buf -> new BookFinished(buf.readUtf(64)),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        if (ctx.get().getSender() != null) SkillBooks.finish(ctx.get().getSender(), m.book());
                    });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, BooksRead.class, (m, buf) -> {
                    buf.writeCollection(m.read(), FriendlyByteBuf::writeUtf);
                    buf.writeUtf(m.learned());
                }, buf -> new BooksRead(buf.readList(FriendlyByteBuf::readUtf), buf.readUtf()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> SkillBookScreen.onRead(m));
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, TitleList.class, (m, buf) -> {
                    buf.writeCollection(m.earned(), FriendlyByteBuf::writeUtf);
                    buf.writeUtf(m.chosen());
                    buf.writeUtf(m.look());
                }, buf -> new TitleList(buf.readList(FriendlyByteBuf::readUtf), buf.readUtf(), buf.readUtf()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> TitleNames.received(m));
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(5, ChooseTitle.class, (m, buf) -> buf.writeUtf(m.title(), 64), buf -> new ChooseTitle(buf.readUtf(64)),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        if (ctx.get().getSender() != null) Titles.choose(ctx.get().getSender(), m.title());
                    });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(6, FillGrid.class, (m, buf) -> {
                    buf.writeResourceLocation(m.recipe());
                    buf.writeVarInt(m.times());
                }, buf -> new FillGrid(buf.readResourceLocation(), buf.readVarInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        if (ctx.get().getSender() != null) GridFill.fill(ctx.get().getSender(), m.recipe(), m.times());
                    });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(9, StoryOrder.class, (m, buf) -> buf.writeUtf(m.json(), 200_000), buf -> new StoryOrder(buf.readUtf(200_000)),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> Storylines.received(m.json()));
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(7, AskLocks.class, (m, buf) -> {}, buf -> new AskLocks(),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        if (ctx.get().getSender() != null) sendTo(ctx.get().getSender(), new OpenLocks(MaisterEvents.open(ctx.get().getSender())));
                    });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(8, OpenLocks.class, (m, buf) -> buf.writeCollection(m.skills(), FriendlyByteBuf::writeUtf),
                buf -> new OpenLocks(buf.readList(FriendlyByteBuf::readUtf)),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> Locks.received(m.skills()));
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        toClient(10, PartyNews.State.class, PartyNews::write, PartyNews::state, m -> ClientParty.received(m));
        toClient(11, PartyNews.Healths.class, PartyNews::write, PartyNews::healths, m -> ClientParty.received(m));
        toClient(12, PartyNews.Call.class, PartyNews::write, PartyNews::call, m -> ClientParty.received(m));
        toClient(13, PartyNews.Spoiler.class, PartyNews::write, PartyNews::spoiler, m -> ClientParty.received(m));
        toClient(15, Evenings.Song.class, (m, buf) -> buf.writeBlockPos(m.from()).writeLong(m.order()), buf -> new Evenings.Song(buf.readBlockPos(), buf.readLong()), m -> TavernSongs.received(m));
        toClient(17, BattleWatch.News.class, (m, buf) -> buf.writeEnum(m.kind()).writeUtf(m.boss()), buf -> new BattleWatch.News(buf.readEnum(BattleWatch.Kind.class), buf.readUtf()), m -> BattleNews.received(m));
        CHANNEL.registerMessage(16, BoardServer.HandIn.class, (m, buf) -> buf.writeVarInt(m.slot()), buf -> new BoardServer.HandIn(buf.readVarInt()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> {
                if (ctx.get().getSender() != null && ModList.get().isLoaded("bountiful")) BoardServer.handIn(ctx.get().getSender(), m.slot());
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(14, PartyNews.Act.class, PartyNews::write, PartyNews::act, (m, ctx) -> {
            ctx.get().enqueueWork(() -> {
                if (ctx.get().getSender() != null) Parties.act(ctx.get().getSender(), m);
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static <T> void toClient(int id, Class<T> kind, BiConsumer<T, FriendlyByteBuf> write, Function<FriendlyByteBuf, T> read, Consumer<T> received) {
        CHANNEL.registerMessage(id, kind, write, read, (m, ctx) -> {
            ctx.get().enqueueWork(() -> received.accept(m));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendTo(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** To everyone who sees it, and to a player on it. */
    public static void sendAround(net.minecraft.world.entity.Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), message);
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    private static void writeSeed(SetSeasonSeed m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.colony());
        buf.writeBlockPos(m.field());
        buf.writeEnum(m.season());
        buf.writeItem(m.seed());
    }

    private static void writeClearing(SetClearing m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.colony());
        buf.writeBlockPos(m.field());
        buf.writeBoolean(m.clear());
    }

    private static void onServer(Supplier<NetworkEvent.Context> context, int colonyId, BlockPos pos, Consumer<SeasonPlan> change) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player == null) return;
            IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, player.level());
            if (colony != null && colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS)) edit(colony, pos, change);
        });
        context.get().setPacketHandled(true);
    }

    /** Changes a field's plan, if its farm is high enough level. */
    public static void edit(IColony colony, BlockPos pos, Consumer<SeasonPlan> change) {
        colony.getBuildingManager().getBuildingExtension(f -> f instanceof FarmField && f.getPosition().equals(pos)).ifPresent(f -> {
            FarmField field = (FarmField) f;
            IBuilding farm = field.isTaken() ? colony.getBuildingManager().getBuilding(field.getBuildingId()) : null;
            if (farm == null || farm.getBuildingLevel() < SeasonalFarming.UNLOCK_LEVEL) return;

            SeasonalField seasonal = (SeasonalField) field;
            SeasonPlan plan = seasonal.vatra$getPlan();
            if (plan == null) plan = new SeasonPlan(field.getSeed());
            change.accept(plan);
            seasonal.vatra$setPlan(plan);
            SeasonalFarming.followSeason(field, farm);
            colony.getBuildingManager().markBuildingExtensionsDirty();
        });
    }
}
