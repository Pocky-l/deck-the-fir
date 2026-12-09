package com.pockyl.deck_the_fir.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.pockyl.deck_the_fir.registry.ModContent;

/**
 * The tree's stand block: what hangs on which hook. Every change goes to the clients around in the update tag with what just
 * happened ({@link Change}), so everyone sees the ornament fly in, the branch dip, the light come on. Everything that only
 * moves (sway, springs, swinging) is worked out by each client and never sent.
 */
public final class FirTreeBlockEntity extends BlockEntity {
    /** Block event: the tree was hit and shakes. */
    public static final int EVENT_SHAKE = 1;
    private static final String CHANGE = "Change";

    private final Ornaments ornaments = new Ornaments();
    private Change change = Change.NONE;
    private boolean loadedOnce;
    /** Whatever the client keeps for this tree (its motion); never touched on the server. */
    public Object clientState;

    public FirTreeBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.FIR_TREE_ENTITY, pos, state);
    }

    public Ornaments ornaments() {
        return ornaments;
    }

    /** The last change, as the clients were told; {@link Change#NONE} before any. */
    public Change lastChange() {
        return change;
    }

    /** What changed on the tree: an ornament hung, taken or moved, by whom (entity id, or -1), numbered. */
    public record Change(Kind kind, String hook, String from, int player, int serial) {
        public static final Change NONE = new Change(Kind.NONE, "", "", -1, 0);

        public enum Kind { NONE, HANG, TAKE, MOVE }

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
        if (stack.isEmpty() || ornaments.has(hook) || FirModel.get().hook(hook) == null) {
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
        if (!ornaments.has(from) || ornaments.has(to) || FirModel.get().hook(to) == null) {
            return false;
        }
        ornaments.put(to, ornaments.remove(from));
        changed(new Change(Change.Kind.MOVE, to, from, by == null ? -1 : by.getId(), change.serial + 1));
        return true;
    }

    private void changed(Change what) {
        change = what;
        setChanged();
        if (level != null && !level.isClientSide) {
            FirTreeBlock.setLight(level, worldPosition, ornaments.light());
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** After placing: the light of what the item brought along. */
    public void updateLight() {
        if (level != null && !level.isClientSide) {
            FirTreeBlock.setLight(level, worldPosition, ornaments.light());
        }
    }

    // --- Saving and syncing ------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(Ornaments.TAG, ornaments.save());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        Ornaments before = null;
        if (loadedOnce && level != null && level.isClientSide) {
            before = new Ornaments();
            before.load(ornaments.save());
        }
        ornaments.load(tag.getList(Ornaments.TAG, Tag.TAG_COMPOUND));
        Change previous = change;
        if (tag.contains(CHANGE)) {
            change = Change.load(tag.getCompound(CHANGE));
        }
        if (before != null && change.serial != previous.serial) {
            TreeEvents.get().changed(this, before, change);
        }
        loadedOnce = true;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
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

    /** The tree reaches past its stand block: a block and a half each way and three blocks up, ornaments included. */
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.getX() - 1.5, worldPosition.getY() - 0.2, worldPosition.getZ() - 1.5,
                worldPosition.getX() + 2.5, worldPosition.getY() + 3.3, worldPosition.getZ() + 2.5);
    }
}
