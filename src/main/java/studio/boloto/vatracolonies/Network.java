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
import net.minecraftforge.network.simple.SimpleChannel;
import sereneseasons.api.season.Season;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Messages the field menu sends to the server. The server checks everything again. */
public final class Network {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VatraColonies.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record SetSeasonSeed(int colony, BlockPos field, Season season, ItemStack seed) {}

    public record SetClearing(int colony, BlockPos field, boolean clear) {}

    private Network() {}

    static void register() {
        CHANNEL.registerMessage(0, SetSeasonSeed.class, Network::writeSeed,
                buf -> new SetSeasonSeed(buf.readVarInt(), buf.readBlockPos(), buf.readEnum(Season.class), buf.readItem()),
                (m, ctx) -> onServer(ctx, m.colony(), m.field(), plan -> {
                    if (SeasonalFarming.isPlantable(m.seed())) plan.setSeed(m.season(), m.seed());
                }), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SetClearing.class, Network::writeClearing,
                buf -> new SetClearing(buf.readVarInt(), buf.readBlockPos(), buf.readBoolean()),
                (m, ctx) -> onServer(ctx, m.colony(), m.field(), plan -> plan.setClearOutOfSeason(m.clear())),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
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
