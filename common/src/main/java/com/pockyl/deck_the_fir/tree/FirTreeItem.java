package com.pockyl.deck_the_fir.tree;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import com.pockyl.deck_the_fir.registry.ModContent;

import java.util.function.Consumer;

/**
 * The tree as an item: what hung on it stays on it (its block entity data) and is back on the branches once it is placed, as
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
            CompoundTag tag = new CompoundTag();
            tag.putInt(FirTreeBlockEntity.SIZE, size.blocks);
            stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(ModContent.FIR_TREE_ENTITY, tag));
        }
        return stack;
    }

    /** How tall the tree in {@code stack} is. */
    public static FirSize size(ItemStack stack) {
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || !data.contains(FirTreeBlockEntity.SIZE)) {
            return FirSize.MEDIUM;
        }
        // Asked for every item drawn: read in place, never copied.
        return FirSize.of(data.getUnsafe().getIntOr(FirTreeBlockEntity.SIZE, FirSize.MEDIUM.blocks));
    }

    @Override
    public Component getName(ItemStack stack) {
        FirSize size = size(stack);
        return size == FirSize.MEDIUM ? super.getName(stack)
                : Component.translatable(getDescriptionId() + "." + size.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** How many ornaments the stack carries. */
    public static int ornaments(ItemStack stack) {
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? 0 : Ornaments.countIn(data.copyTagWithoutId());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        int count = ornaments(stack);
        if (count > 0) {
            lines.accept(Component.translatable("item.deck_the_fir.fir_tree.ornaments", count).withStyle(ChatFormatting.GRAY));
        }
    }
}
