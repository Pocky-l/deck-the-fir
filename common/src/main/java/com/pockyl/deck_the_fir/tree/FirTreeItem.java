package com.pockyl.deck_the_fir.tree;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import com.pockyl.deck_the_fir.registry.ModContent;

import java.util.List;

/**
 * The tree as an item: what hung on it stays on it ({@code BlockEntityTag}) and is back on the branches once it is placed, as
 * tall as it stood.
 */
public final class FirTreeItem extends BlockItem {
    public FirTreeItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** A fresh tree of {@code size}; the crafted one carries no tag at all. */
    public static ItemStack of(FirSize size) {
        ItemStack stack = new ItemStack(ModContent.FIR_TREE_ITEM);
        if (size != FirSize.MEDIUM) {
            stack.getOrCreateTagElement(BLOCK_ENTITY_TAG).putInt(FirTreeBlockEntity.SIZE, size.blocks);
        }
        return stack;
    }

    /** How tall the tree in {@code stack} is. */
    public static FirSize size(ItemStack stack) {
        CompoundTag tag = BlockItem.getBlockEntityData(stack);
        return tag != null && tag.contains(FirTreeBlockEntity.SIZE) ? FirSize.of(tag.getInt(FirTreeBlockEntity.SIZE)) : FirSize.MEDIUM;
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        FirSize size = size(stack);
        String id = super.getDescriptionId(stack);
        return size == FirSize.MEDIUM ? id : id + "." + size.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** How many ornaments the stack carries. */
    public static int ornaments(ItemStack stack) {
        return Ornaments.countIn(BlockItem.getBlockEntityData(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        int count = ornaments(stack);
        if (count > 0) {
            lines.add(Component.translatable("item.deck_the_fir.fir_tree.ornaments", count).withStyle(ChatFormatting.GRAY));
        }
    }
}
