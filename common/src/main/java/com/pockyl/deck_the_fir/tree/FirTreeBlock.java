package com.pockyl.deck_the_fir.tree;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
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
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A fir in a stand, {@link #SIZE} blocks tall: placed like a door, its stand block ({@link TreePart#BASE}) keeps the ornaments,
 * the blocks above only hold the room. Breaking any of them takes the whole tree down; the stand block drops the tree with
 * everything that hangs on it. The light it gives off follows the lights hung on it ({@link #LIGHT}, the same on all of them).
 *
 * <p>It is alive: bone meal grows it a block taller, shears cut it a block shorter ({@link #resize}).
 */
public final class FirTreeBlock extends HorizontalDirectionalBlock implements EntityBlock, BonemealableBlock {
    public static final EnumProperty<TreePart> PART = EnumProperty.create("part", TreePart.class);
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    /** How many blocks tall the tree is ({@link FirSize}); a tree from before there were sizes reads as three. */
    public static final IntegerProperty SIZE = IntegerProperty.create("size", FirSize.LEAST, FirSize.MOST);

    private static final VoxelShape BASE_SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape MIDDLE_SHAPE = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape TOP_SHAPE = Block.box(4, 0, 4, 12, 15, 12);
    /** A tree one block tall, and the foot of one of two. */
    private static final VoxelShape TINY_SHAPE = Block.box(3, 0, 3, 13, 15, 13);
    private static final VoxelShape SMALL_SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    private static final MapCodec<FirTreeBlock> CODEC = simpleCodec(FirTreeBlock::new);

    public FirTreeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, TreePart.BASE).setValue(LIGHT, 0)
                .setValue(SIZE, FirSize.MEDIUM.blocks));
    }

    @Override
    protected MapCodec<FirTreeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIGHT, SIZE);
    }

    /** The stand block of the tree that {@code pos} is part of. */
    public static BlockPos base(BlockPos pos, BlockState state) {
        return state.hasProperty(PART) ? pos.below(state.getValue(PART).height) : pos;
    }

    /** How tall the tree is that {@code state} is a part of. */
    public static FirSize size(BlockState state) {
        return state.hasProperty(SIZE) ? FirSize.of(state.getValue(SIZE)) : FirSize.MEDIUM;
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        FirSize size = FirTreeItem.size(context.getItemInHand());
        if (pos.getY() + size.blocks > level.getMaxBuildHeight()) {
            return null;
        }
        for (int up = 1; up < size.blocks; up++) {
            if (!level.getBlockState(pos.above(up)).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(SIZE, size.blocks);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int up = 1; up < size(state).blocks; up++) {
            level.setBlock(pos.above(up), state.setValue(PART, TreePart.at(up)), Block.UPDATE_ALL);
        }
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
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
            BlockPos neighborPos) {
        TreePart part = state.getValue(PART);
        if (direction == Direction.UP && part.height < size(state).blocks - 1) {
            boolean whole = neighbor.is(this) && neighbor.getValue(PART).height == part.height + 1;
            return whole ? state : Blocks.AIR.defaultBlockState();
        }
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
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
        int up = state.getValue(PART).height;
        int blocks = size(state).blocks;
        if (blocks == 1) {
            return TINY_SHAPE;
        }
        if (up == 0) {
            return blocks == 2 ? SMALL_SHAPE : BASE_SHAPE;
        }
        return up >= blocks - 1 ? TOP_SHAPE : MIDDLE_SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // The stand is a baked model under the base; the tree itself is drawn by its renderer.
        return state.getValue(PART) == TreePart.BASE ? RenderShape.MODEL : RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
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
        if (!level.isClientSide) {
            BlockPos base = base(pos, state);
            level.blockEvent(base, this, FirTreeBlockEntity.EVENT_SHAKE, 0);
        }
    }

    @Override
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && entity.triggerEvent(id, param);
    }

    // --- Growing and cutting back -----------------------------------------------------------------------------------------

    /** Whether {@code stack} is what makes a tree taller or shorter: a click with it is not meant for the ornaments. */
    public static boolean tends(ItemStack stack) {
        return stack.is(Items.BONE_MEAL) || stack.getItem() instanceof ShearsItem;
    }

    /** Whether the tree standing on {@code base} has a taller size to grow into, and the room over it. */
    private static boolean canGrow(LevelReader level, BlockPos base, BlockState state) {
        int blocks = size(state).blocks;
        BlockPos over = base.above(blocks);
        return blocks < FirSize.MOST && over.getY() < level.getMaxBuildHeight() && level.getBlockState(over).canBeReplaced();
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return canGrow(level, base(pos, state), state);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        resize(level, base(pos, state), FirSize.of(size(state).blocks + 1));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!tends(stack) || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockPos base = base(pos, state);
        boolean shears = stack.getItem() instanceof ShearsItem;
        if (!shears && canGrow(level, base, state)) {
            // The bone meal does the rest itself, as on any plant.
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            if (shears && size(state).blocks > FirSize.LEAST) {
                resize(server, base, FirSize.of(size(state).blocks - 1));
                popResourceFromFace(level, base, state.getValue(FACING), new ItemStack(Items.SPRUCE_LEAVES));
                level.playSound(null, pos, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(player, GameEvent.SHEAR, pos);
                player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                // No taller, no shorter, or no room over it: it only shakes.
                level.blockEvent(base, this, FirTreeBlockEntity.EVENT_SHAKE, 0);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Makes the tree standing on {@code base} {@code size} tall: it grows into the blocks over it (which must be free) or leaves
     * them. Its ornaments move to the nearest hooks of its new shape; those it has no hook for fall in front of it.
     */
    public static void resize(ServerLevel level, BlockPos base, FirSize size) {
        BlockState state = level.getBlockState(base);
        if (!(state.getBlock() instanceof FirTreeBlock) || state.getValue(PART) != TreePart.BASE || size(state) == size
                || !(level.getBlockEntity(base) instanceof FirTreeBlockEntity tree)) {
            return;
        }
        FirModel before = tree.model();
        int old = size(state).blocks;
        // The blocks that stay learn the new size first, untouched by their neighbours: none of them misses one above it.
        for (int up = 0; up < Math.min(old, size.blocks); up++) {
            BlockPos at = base.above(up);
            level.setBlock(at, state.setValue(SIZE, size.blocks).setValue(PART, TreePart.at(up)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (int up = old; up < size.blocks; up++) {
            level.setBlock(base.above(up), state.setValue(SIZE, size.blocks).setValue(PART, TreePart.at(up)), Block.UPDATE_ALL);
        }
        for (int up = old - 1; up >= size.blocks; up--) {
            BlockPos at = base.above(up);
            level.levelEvent(2001, at, Block.getId(level.getBlockState(at)));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (ItemStack fallen : tree.reshape(before)) {
            popResourceFromFace(level, base, state.getValue(FACING), fallen);
        }
        level.gameEvent(null, GameEvent.BLOCK_CHANGE, base);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return FirTreeItem.of(size(state));
    }

    /** Sets the light of all the blocks of the tree standing on {@code base}. */
    public static void setLight(Level level, BlockPos base, int light) {
        int blocks = size(level.getBlockState(base)).blocks;
        for (int up = 0; up < blocks; up++) {
            BlockPos at = base.above(up);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof FirTreeBlock && state.getValue(LIGHT) != light) {
                level.setBlock(at, state.setValue(LIGHT, light), Block.UPDATE_CLIENTS);
            }
        }
    }
}
