package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.registry.ModSounds;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.OrnamentKind;

/** The tree's sounds, played by each client where it sees the thing happen, so they match its animation. */
final class TreeSounds {
    private TreeSounds() {
    }

    /** An ornament landed on its hook: the hook clinks, the needles rustle, a heavy thing a little lower. */
    static void hung(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook, ItemStack stack) {
        float weight = OrnamentKind.weight(stack).load;
        Vec3 at = at(tree, motion, hook);
        play(tree.getLevel(), at, ModSounds.HANG, 0.5F, 1.25F - weight * 0.2F);
        play(tree.getLevel(), at, ModSounds.RUSTLE, 0.35F + weight * 0.2F, 1.1F);
    }

    /** An ornament left its hook. */
    static void taken(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook) {
        Vec3 at = at(tree, motion, hook);
        play(tree.getLevel(), at, ModSounds.TAKE, 0.45F, 1.3F);
        play(tree.getLevel(), at, ModSounds.RUSTLE, 0.3F, 1.2F);
    }

    /** The cursor found a free hook that a click would hang on. */
    static void hook(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook) {
        play(tree.getLevel(), at(tree, motion, hook), ModSounds.HOOK, 0.12F, 1.8F);
    }

    /** A chiming thing rung by its own swing: a bell low and soft, anything else a glassy chime. */
    static void chime(FirTreeBlockEntity tree, TreeMotion motion, TreeMotion.Branch branch, float strength) {
        boolean bell = branch.stack.is(Items.BELL);
        play(tree.getLevel(), at(tree, motion, branch.hook), bell ? ModSounds.BELL : ModSounds.CHIME,
                bell ? 0.1F + 0.2F * strength : 0.25F + 0.5F * strength, (bell ? 1.5F : 1.0F) + motion.random.nextFloat() * 0.4F);
    }

    /** Someone walked through the branches. */
    static void brushed(FirTreeBlockEntity tree, double x, double y, double z, float strength) {
        Level level = tree.getLevel();
        if (level != null && Minecraft.getInstance().player != null) {
            level.playLocalSound(x, y, z, ModSounds.RUSTLE, SoundSource.BLOCKS, 0.25F + 0.4F * strength, 0.9F + level.getRandom().nextFloat() * 0.2F, false);
        }
    }

    /** The whole tree shaken by a hit. */
    static void shaken(FirTreeBlockEntity tree) {
        play(tree.getLevel(), middle(tree), ModSounds.RUSTLE, 0.8F, 0.9F);
    }

    /** The last free hook taken. */
    static void decorated(FirTreeBlockEntity tree) {
        Vec3 at = middle(tree);
        play(tree.getLevel(), at, ModSounds.DECORATED, 1.0F, 1.0F);
        play(tree.getLevel(), at, ModSounds.CHIME, 0.7F, 1.5F);
    }

    /** A star set on the top. */
    static void star(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook) {
        play(tree.getLevel(), at(tree, motion, hook), ModSounds.STAR, 0.35F, 1.8F);
    }

    private static Vec3 middle(FirTreeBlockEntity tree) {
        return Vec3.atBottomCenterOf(tree.getBlockPos()).add(0.0, tree.size().blocks / 2.0, 0.0);
    }

    static Vec3 at(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook) {
        return TreeMotion.toWorld(motion.pose.hook(hook, new Vector3f()), tree.getBlockPos(), TreeMotion.facing(tree));
    }

    private static void play(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (level != null && Minecraft.getInstance().player != null) {
            level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
        }
    }
}
