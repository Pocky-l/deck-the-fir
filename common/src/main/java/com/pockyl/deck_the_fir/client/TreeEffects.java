package com.pockyl.deck_the_fir.client;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;

/** The tree's particles, seen by each client where the thing happens: needles shaken loose, the sparkle of a full tree. */
final class TreeEffects {
    private static ParticleOptions needle;

    private TreeEffects() {
    }

    private static ParticleOptions needle() {
        if (needle == null) {
            needle = new BlockParticleOption(ParticleTypes.BLOCK, ModContent.FIR_TREE.defaultBlockState());
        }
        return needle;
    }

    /** A few needles knocked off at a hook. */
    static void needles(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook, int count) {
        Vec3 at = TreeSounds.at(tree, motion, hook);
        needles(tree.getLevel(), at.x, at.y, at.z, count, 0.3);
    }

    /** {@code count} needles falling from about {@code x, y, z}, scattered over {@code spread} blocks. */
    static void needles(Level level, double x, double y, double z, int count, double spread) {
        if (level == null) {
            return;
        }
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            level.addParticle(needle(), x + (random.nextDouble() - 0.5) * spread, y + (random.nextDouble() - 0.5) * spread * 0.5,
                    z + (random.nextDouble() - 0.5) * spread, 0.0, 0.0, 0.0);
        }
    }

    /** The whole tree shaken: needles all round it. */
    static void shaken(FirTreeBlockEntity tree) {
        Vec3 middle = Vec3.atBottomCenterOf(tree.getBlockPos());
        needles(tree.getLevel(), middle.x, middle.y + 1.4, middle.z, 8, 1.8);
    }

    /** Every hook taken: a sparkle rises from each ornament. */
    static void decorated(FirTreeBlockEntity tree, TreeMotion motion) {
        Level level = tree.getLevel();
        if (level == null) {
            return;
        }
        RandomSource random = level.random;
        for (TreeMotion.Branch branch : motion.branches) {
            Vec3 at = TreeSounds.at(tree, motion, branch.hook);
            level.addParticle(ParticleTypes.END_ROD, at.x, at.y - 0.2, at.z, (random.nextDouble() - 0.5) * 0.03,
                    0.02 + random.nextDouble() * 0.03, (random.nextDouble() - 0.5) * 0.03);
        }
    }
}
