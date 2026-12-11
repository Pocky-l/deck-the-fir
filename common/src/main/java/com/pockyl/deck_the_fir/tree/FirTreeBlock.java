package com.pockyl.deck_the_fir.tree;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A fir in a stand, three blocks tall: placed like a door, its stand block ({@link TreePart#BASE}) keeps the ornaments, the
 * two blocks above only hold the room. Breaking any of them takes the whole tree down; the stand block drops the tree with
 * everything that hangs on it. The light it gives off follows the lights hung on it ({@link #LIGHT}, the same on all three).
 */
public final class FirTreeBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final EnumProperty<TreePart> PART = EnumProperty.create("part", TreePart.class);
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);

    private static final VoxelShape BASE_SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape MIDDLE_SHAPE = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape TOP_SHAPE = Block.box(4, 0, 4, 12, 15, 12);

    private static final MapCodec<FirTreeBlock> CODEC = simpleCodec(FirTreeBlock::new);

    public FirTreeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, TreePart.BASE).setValue(LIGHT, 0));
    }

    @Override
    protected MapCodec<FirTreeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIGHT);
    }

    /** The stand block of the tree that {@code pos} is part of. */
    public static BlockPos base(BlockPos pos, BlockState state) {
        return state.hasProperty(PART) ? pos.below(state.getValue(PART).height) : pos;
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() + 2 > level.getMaxY()) {
            return null;
        }
        for (int up = 1; up <= 2; up++) {
            if (!level.getBlockState(pos.above(up)).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(PART, TreePart.MIDDLE), Block.UPDATE_ALL);
        level.setBlock(pos.above(2), state.setValue(PART, TreePart.TOP), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof FirTreeBlockEntity tree) {
            tree.updateLight();
        }
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == TreePart.BASE) {
            BlockPos below = pos.below();
            return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, SupportType.CENTER);
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(PART).height == state.getValue(PART).height - 1;
    }

    @Override
    public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        TreePart part = state.getValue(PART);
        if (direction == Direction.UP && part != TreePart.TOP) {
            boolean whole = neighbor.is(this) && neighbor.getValue(PART).height == part.height + 1;
            return whole ? state : Blocks.AIR.defaultBlockState();
        }
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()) {
            // As a door's lower half: in creative mode the stand block goes without a drop, whichever block was hit.
            BlockPos base = base(pos, state);
            if (!base.equals(pos) && level.getBlockState(base).is(this)) {
                level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, base, Block.getId(level.getBlockState(pos)));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case BASE -> BASE_SHAPE;
            case MIDDLE -> MIDDLE_SHAPE;
            case TOP -> TOP_SHAPE;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // The stand is a baked model under the base; the tree itself is drawn by its renderer.
        return state.getValue(PART) == TreePart.BASE ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    public int getLightDampening(BlockState state) {
        return 0;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == TreePart.BASE ? new FirTreeBlockEntity(pos, state) : null;
    }

    @Override
    public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        // A hit shakes the whole tree for everyone around; breaking goes on as usual.
        if (!level.isClientSide()) {
            BlockPos base = base(pos, state);
            level.blockEvent(base, this, FirTreeBlockEntity.EVENT_SHAKE, 0);
        }
    }

    @Override
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && entity.triggerEvent(id, param);
    }

    /** Sets the light of all three blocks of the tree standing on {@code base}. */
    public static void setLight(Level level, BlockPos base, int light) {
        for (int up = 0; up <= 2; up++) {
            BlockPos at = base.above(up);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof FirTreeBlock && state.getValue(LIGHT) != light) {
                level.setBlock(at, state.setValue(LIGHT, light), Block.UPDATE_CLIENTS);
            }
        }
    }
}
