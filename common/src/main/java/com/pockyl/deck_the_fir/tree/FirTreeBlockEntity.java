package com.pockyl.deck_the_fir.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.pockyl.deck_the_fir.registry.ModContent;

import java.util.List;
import java.util.function.Predicate;

/**
 * The tree's stand block: what hangs on which hook. Every change goes to the clients around in the update tag with what just
 * happened ({@link Change}), so everyone sees the ornament fly in, the branch dip, the light come on. Everything that only
 * moves (sway, springs, swinging) is worked out by each client and never sent.
 */
public final class FirTreeBlockEntity extends BlockEntity {
    /** Block event: the tree was hit and shakes. */
    public static final int EVENT_SHAKE = 1;
    private static final String CHANGE = "Change";
    /** The seed the tree grew from: kept on the item, so a tree taken down and put up again is the same tree. */
    public static final String SEED = "Seed";
    /** How tall the tree is, for the item it becomes ({@link FirTreeItem#size}); the standing tree's block state says it. */
    public static final String SIZE = "Size";

    private long seed = java.util.concurrent.ThreadLocalRandom.current().nextLong();
    private final Ornaments ornaments = new Ornaments();
    private final Decor decor = new Decor();
    private Change change = Change.NONE;
    private boolean loadedOnce;
    /** Whatever the client keeps for this tree (its motion); never touched on the server. */
    public Object clientState;

    public FirTreeBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.FIR_TREE_ENTITY, pos, state);
    }

    public long seed() {
        return seed;
    }

    /** How tall this tree is. */
    public FirSize size() {
        return FirTreeBlock.size(getBlockState());
    }

    /** The shape this tree grew into. */
    public FirModel model() {
        return FirModel.of(seed, size());
    }

    public Ornaments ornaments() {
        return ornaments;
    }

    /** What the tree is dressed in besides its ornaments. */
    public Decor decor() {
        return decor;
    }

    /** The last change, as the clients were told; {@link Change#NONE} before any. */
    public Change lastChange() {
        return change;
    }

    /** What changed on the tree: an ornament hung, taken or moved, by whom (entity id, or -1), numbered. */
    public record Change(Kind kind, String hook, String from, int player, int serial) {
        public static final Change NONE = new Change(Kind.NONE, "", "", -1, 0);

        /**
         * {@code DECOR}: the tree's decorations changed; {@code hook} is the kind's id (empty: all of them), {@code from} "on" or
         * "off". {@code SIZE}: it grew or was cut back, {@code from} its blocks before.
         */
        public enum Kind { NONE, HANG, TAKE, MOVE, DECOR, SIZE }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Kind", kind.name());
            tag.putString("Hook", hook);
            tag.putString("From", from);
            tag.putInt("Player", player);
            tag.putInt("Serial", serial);
            return tag;
        }

        static Change load(CompoundTag tag) {
            Kind kind;
            try {
                kind = Kind.valueOf(tag.getString("Kind"));
            } catch (IllegalArgumentException e) {
                kind = Kind.NONE;
            }
            return new Change(kind, tag.getString("Hook"), tag.getString("From"), tag.getInt("Player"), tag.getInt("Serial"));
        }
    }

    // --- Changes, on the server -------------------------------------------------------------------------------------

    /** Hangs one item of {@code stack} on a free hook; false when the hook is taken or unknown. */
    public boolean hang(String hook, ItemStack stack, Player by) {
        if (stack.isEmpty() || ornaments.has(hook) || model().hook(hook) == null) {
            return false;
        }
        ornaments.put(hook, stack);
        changed(new Change(Change.Kind.HANG, hook, "", by == null ? -1 : by.getId(), change.serial + 1));
        return true;
    }

    /** Takes the ornament off a hook; empty when nothing hangs there. */
    public ItemStack take(String hook, Player by) {
        ItemStack taken = ornaments.remove(hook);
        if (!taken.isEmpty()) {
            changed(new Change(Change.Kind.TAKE, hook, "", by == null ? -1 : by.getId(), change.serial + 1));
        }
        return taken;
    }

    /** Moves an ornament from one hook to a free one. */
    public boolean move(String from, String to, Player by) {
        if (!ornaments.has(from) || ornaments.has(to) || model().hook(to) == null) {
            return false;
        }
        ornaments.put(to, ornaments.remove(from));
        changed(new Change(Change.Kind.MOVE, to, from, by == null ? -1 : by.getId(), change.serial + 1));
        return true;
    }

    /**
     * Changes the tree's decorations with {@code edit} (false when it changed nothing); {@code kind} is what was changed (null:
     * the whole dress), {@code on} whether something went on rather than off. Every client is told.
     */
    public boolean dress(Predicate<Decor> edit, Decor.Kind kind, boolean on, Player by) {
        if (!edit.test(decor)) {
            return false;
        }
        changed(new Change(Change.Kind.DECOR, kind == null ? "" : kind.id, on ? "on" : "off", by == null ? -1 : by.getId(), change.serial + 1));
        return true;
    }

    /**
     * The tree has grown or been cut back from the shape {@code before}: what hung on it moves to the nearest hooks of its shape
     * now. Returns what found no hook: the caller's to drop.
     */
    List<ItemStack> reshape(FirModel before) {
        List<ItemStack> fallen = ornaments.refit(before, model());
        changed(new Change(Change.Kind.SIZE, "", String.valueOf(before.size().blocks), -1, change.serial + 1));
        return fallen;
    }

    /** The block light of everything on the tree: the brighter of its ornaments and its string lights, and a third of the other. */
    public int light() {
        int hung = ornaments.light();
        int strung = decor.light();
        return Math.min(14, Math.max(hung, strung) + Math.min(hung, strung) / 3);
    }

    private void changed(Change what) {
        change = what;
        setChanged();
        if (level != null && !level.isClientSide) {
            FirTreeBlock.setLight(level, worldPosition, light());
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** After placing: the light of what the item brought along. */
    public void updateLight() {
        if (level != null && !level.isClientSide && !isRemoved()) {
            FirTreeBlock.setLight(level, worldPosition, light());
        }
    }

    // --- Saving and syncing ------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong(SEED, seed);
        tag.putInt(SIZE, size().blocks);
        tag.put(Ornaments.TAG, ornaments.save(registries));
        tag.put(Decor.TAG, decor.save());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Ornaments before = null;
        if (loadedOnce && level != null && level.isClientSide) {
            before = new Ornaments();
            before.load(ornaments.save(registries), model(), registries);
        }
        if (tag.contains(SEED)) {
            seed = tag.getLong(SEED);
        }
        ornaments.load(tag.getList(Ornaments.TAG, Tag.TAG_COMPOUND), model(), registries);
        if (tag.contains(Decor.TAG)) {
            decor.load(tag.getCompound(Decor.TAG));
        }
        Change previous = change;
        if (tag.contains(CHANGE)) {
            change = Change.load(tag.getCompound(CHANGE));
        }
        if (before != null && change.serial != previous.serial) {
            if (change.kind == Change.Kind.SIZE) {
                TreeEvents.get().resized(this);
            } else if (change.kind == Change.Kind.DECOR) {
                TreeEvents.get().dressed(this, Decor.Kind.byId(change.hook), !"off".equals(change.from), change.player);
            } else {
                TreeEvents.get().changed(this, before, change);
            }
        }
        loadedOnce = true;
        // Read while in the world (a command, a structure, a schematic): the blocks' light follows on the next tick.
        if (level instanceof ServerLevel server) {
            server.getServer().tell(new TickTask(server.getServer().getTickCount(), this::updateLight));
        }
    }

    /** The tree's item carries the whole tree: what its loot table copies, and what placing it reads back. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (level != null) {
            CompoundTag tag = saveCustomOnly(level.registryAccess());
            BlockEntity.addEntityType(tag, getType());
            components.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put(CHANGE, change.save());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_SHAKE) {
            if (level != null && level.isClientSide) {
                TreeEvents.get().shaken(this, param);
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** The tree reaches past its stand block: out as far as its branches and up as far as it is tall, ornaments included. */
    public AABB getRenderBoundingBox() {
        int blocks = size().blocks;
        double out = 0.5 + blocks / 3.0;
        return new AABB(worldPosition.getX() - out, worldPosition.getY() - 0.2, worldPosition.getZ() - out,
                worldPosition.getX() + 1.0 + out, worldPosition.getY() + blocks + 0.3, worldPosition.getZ() + 1.0 + out);
    }
}
