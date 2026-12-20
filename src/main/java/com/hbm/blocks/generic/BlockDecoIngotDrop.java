package com.hbm.blocks.generic;

import com.hbm.config.GeneralConfig;
import dev.golem.core.world.CompatBlock;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Metal deco block that, when mined with the proper tool, has a configurable chance
 * (default 40%) to drop 2-5 ingots of its material instead of the block itself.
 */
public class BlockDecoIngotDrop extends CompatBlock {

    private final Supplier<Item> ingot;

    public BlockDecoIngotDrop(Properties properties, Supplier<Item> ingot) {
        super(properties);
        this.ingot = ingot;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        //? if >=26.1 {
        if (params.getOptionalParameter(LootContextParams.TOOL) == null) {
            return List.of();
        }
        //?} else {
        /*ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (tool == null || tool.isEmpty() || !tool.isCorrectToolForDrops(state)) {
            return List.of();
        }
        *///?}
        RandomSource rand = params.getLevel().getRandom();
        double chance = GeneralConfig.decoBlockIngotDropChance;
        if (chance > 0.0D && rand.nextDouble() < chance) {
            int min = Math.max(1, GeneralConfig.decoBlockIngotMin);
            int max = Math.max(min, GeneralConfig.decoBlockIngotMax);
            int count = min + rand.nextInt(max - min + 1);
            return List.of(new ItemStack(ingot.get(), count));
        }
        return List.of(new ItemStack(this));
    }
}
