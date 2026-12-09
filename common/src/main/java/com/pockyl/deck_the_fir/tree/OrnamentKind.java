package com.pockyl.deck_the_fir.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;

import com.pockyl.deck_the_fir.DeckTheFir;

/**
 * What an item is as an ornament: how brightly it glows, how heavy it hangs, whether it rings, whether it is a star. Tags of
 * the mod's namespace say it for any item (datapacks and other mods add theirs); the defaults come from the item itself.
 */
public final class OrnamentKind {
    /** Glowing things beyond the blocks that give off light: dust, berries, ink. */
    public static final TagKey<Item> LIGHTS = tag("lights");
    public static final TagKey<Item> CHIMES = tag("chimes");
    public static final TagKey<Item> STARS = tag("stars");
    public static final TagKey<Item> FEATHER = tag("weight/feather");
    public static final TagKey<Item> LIGHT = tag("weight/light");
    public static final TagKey<Item> HEAVY = tag("weight/heavy");
    public static final TagKey<Item> VERY_HEAVY = tag("weight/very_heavy");

    /** How far a branch bends for each weight class, as a share of the bend a full load gives. */
    public enum Weight {
        FEATHER(0.04F), LIGHT(0.3F), HEAVY(0.7F), VERY_HEAVY(1.4F);

        public final float load;

        Weight(float load) {
            this.load = load;
        }
    }

    private OrnamentKind() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, DeckTheFir.id(path));
    }

    /** Block light 0..15 the ornament gives the tree: a light block's own, a candle as if lit, a tagged item's 10. */
    public static int glow(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.is(ItemTags.CANDLES)) {
            return 9;
        }
        if (stack.getItem() instanceof BlockItem item) {
            int light = item.getBlock().defaultBlockState().getLightEmission();
            if (light > 0) {
                return light;
            }
        }
        if (stack.is(Items.GLOWSTONE_DUST)) {
            return 9;
        }
        if (stack.is(Items.GLOW_BERRIES)) {
            return 12;
        }
        if (stack.is(Items.GLOW_INK_SAC)) {
            return 7;
        }
        if (stack.is(STARS)) {
            return 12;
        }
        return stack.is(LIGHTS) ? 10 : 0;
    }

    public static boolean glows(ItemStack stack) {
        return glow(stack) > 0;
    }

    public static Weight weight(ItemStack stack) {
        if (stack.is(VERY_HEAVY)) {
            return Weight.VERY_HEAVY;
        }
        if (stack.is(HEAVY)) {
            return Weight.HEAVY;
        }
        if (stack.is(LIGHT)) {
            return Weight.LIGHT;
        }
        if (stack.is(FEATHER)) {
            return Weight.FEATHER;
        }
        if (stack.getItem() instanceof BlockItem item) {
            Block block = item.getBlock();
            // A full stone or metal block weighs more than a flower or a torch.
            try {
                return block.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                        ? Weight.HEAVY : Weight.LIGHT;
            } catch (RuntimeException e) {
                return Weight.HEAVY;
            }
        }
        return Weight.LIGHT;
    }

    public static boolean chimes(ItemStack stack) {
        return stack.is(CHIMES);
    }

    public static boolean isStar(ItemStack stack) {
        return stack.is(STARS);
    }
}
