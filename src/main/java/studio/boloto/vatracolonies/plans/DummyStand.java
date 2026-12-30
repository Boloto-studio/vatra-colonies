package studio.boloto.vatracolonies.plans;

import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * The foot of a training dummy in a building plan. Builders don't place living things, so they are asked for a dummy and get this board,
 * which puts the dummy on itself. Guards in the combat academy train here (BuildingCombatAcademyMixin).
 */
public final class DummyStand extends HorizontalDirectionalBlock implements IPlacementHandler {
    private static final ResourceLocation DUMMY = new ResourceLocation("dummmmmmy", "target_dummy");
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VatraColonies.MOD_ID);
    private static final RegistryObject<DummyStand> STAND = BLOCKS.register("dummy_stand", DummyStand::new);
    private static final VoxelShape BOARD = box(2, 0, 2, 14, 1, 14);

    private DummyStand() {
        super(BlockBehaviour.Properties.of().strength(1).sound(SoundType.WOOD).noOcclusion());
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> PlacementHandlers.add(STAND.get())));
    }

    /** A guard's blow makes the dummy next to them shake. */
    public static void hit(LivingEntity guard) {
        for (Entity dummy : dummies(guard.level(), guard.blockPosition(), 3)) {
            dummy.hurt(guard.damageSources().mobAttack(guard), 4);
            return;
        }
    }

    private static List<Entity> dummies(Level level, BlockPos pos, double range) {
        return level.getEntities((Entity) null, new AABB(pos).inflate(range), e -> DUMMY.equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getType())));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BOARD;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!now.is(this) && !level.isClientSide()) {
            for (Entity dummy : dummies(level, pos, 0)) {
                dummy.discard();
                popResource(level, pos, new ItemStack(ForgeRegistries.ITEMS.getValue(DUMMY)));
            }
        }
        super.onRemove(state, level, pos, now, moving);
    }

    @Override
    public boolean canHandle(Level level, BlockPos pos, BlockState state) {
        return state.is(this);
    }

    @Override
    public ActionProcessingResult handle(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete, BlockPos center) {
        level.setBlock(pos, state, UPDATE_ALL);
        if (!level.isClientSide() && dummies(level, pos, 0).isEmpty() && ForgeRegistries.ENTITY_TYPES.containsKey(DUMMY)) {
            Entity dummy = ForgeRegistries.ENTITY_TYPES.getValue(DUMMY).create(level);
            Direction front = state.getValue(FACING);
            if (dummy != null) {
                dummy.moveTo(pos.getX() + .5, pos.getY() + 1 / 16., pos.getZ() + .5, front.toYRot(), 0);
                dummy.setYBodyRot(front.toYRot());
                dummy.setYHeadRot(front.toYRot());
                level.addFreshEntity(dummy);
            }
        }
        return ActionProcessingResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getRequiredItems(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete) {
        return dummies(level, pos, 0).isEmpty() ? List.of(new ItemStack(ForgeRegistries.ITEMS.getValue(DUMMY))) : List.of();
    }
}
