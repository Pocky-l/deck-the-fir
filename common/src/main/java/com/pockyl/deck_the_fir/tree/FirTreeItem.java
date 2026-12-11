package com.pockyl.deck_the_fir.tree;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The tree as an item: what hung on it stays on it (its block entity data) and is back on the branches once it is placed. */
public final class FirTreeItem extends BlockItem {
    public FirTreeItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** How many ornaments the stack carries. */
    public static int ornaments(ItemStack stack) {
        return Ornaments.countIn(stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int count = ornaments(stack);
        if (count > 0) {
            lines.add(Component.translatable("item.deck_the_fir.fir_tree.ornaments", count).withStyle(ChatFormatting.GRAY));
        }
    }
}
