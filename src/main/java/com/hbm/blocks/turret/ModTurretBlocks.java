package com.hbm.blocks.turret;

import dev.golem.core.registry.BlockTag;
import com.hbm.Constants;
import com.hbm.blocks.multiblock.BlockMultiblockCell;
import com.hbm.creativetabs.HbmTab;
import dev.golem.core.registry.Loot;
import dev.golem.core.registry.Preset;
import com.hbm.registration.Presets;
import com.hbm.registration.Reg;
import dev.golem.core.dejson.Variants;
import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The turret pad cell and the turrets that stand on it. */
public final class ModTurretBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Constants.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Constants.MOD_ID);
    private static final Reg REG = Reg.of(BLOCKS, ITEMS);

    // The turrets' item definitions are typed OBJ data (ObjItemDeclarations).
    /** A turret core: drawn by its renderer, turned four ways; drops itself. */
    private static final Preset TURRET = Presets.rendered(Variants.uniform("facing", "north", "east", "south", "west"))
            .and(handle -> handle.loot(Loot.self()));

    /** Shared by every turret, and never given to a player: it has no block item and no loot. */
    public static final RegistryObject<BlockTurretPad> turret_pad = REG.block(
            "turret_pad", BlockTurretPad::new,
            p -> BlockMultiblockCell.rigid(p).strength(5.0F, 100.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()
                    .isSuffocating((state, world, pos) -> false)
                    .isViewBlocking((state, world, pos) -> false))
            .transform(Presets.rendered(Variants.simple()))
            .loot(Loot.nothing())
            .tag(BlockTag.PICKAXE)
            .tag(BlockTag.NEEDS_IRON_TOOL);

    /** Shared by the artillery guns, and likewise never given to a player. */
    public static final RegistryObject<BlockTurretEmplacement> turret_emplacement = REG.block(
            "turret_emplacement", BlockTurretEmplacement::new,
            p -> BlockMultiblockCell.rigid(p).strength(5.0F, 100.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion())
            .transform(Presets.rendered(Variants.simple()))
            .loot(Loot.nothing())
            .tag(BlockTag.PICKAXE)
            .tag(BlockTag.NEEDS_IRON_TOOL);

    public static final RegistryObject<TurretRichard> turret_richard = REG.block(
            "turret_richard", TurretRichard::new, p -> turretProperties(p, 360.0F))
            .transform(TURRET)
            .tag(BlockTag.PICKAXE)
            .tag(BlockTag.NEEDS_IRON_TOOL);

    public static final RegistryObject<TurretHIMARS> turret_himars = REG.block(
            "turret_himars", TurretHIMARS::new, p -> turretProperties(p, 360.0F))
            .transform(TURRET)
            .tag(BlockTag.PICKAXE)
            .tag(BlockTag.NEEDS_IRON_TOOL);

    public static final RegistryObject<TurretArty> turret_arty = REG.block(
            "turret_arty", TurretArty::new, p -> turretProperties(p, 360.0F))
            .transform(TURRET)
            .tag(BlockTag.PICKAXE)
            .tag(BlockTag.NEEDS_IRON_TOOL);

    static {
        blockItem("turret_richard", turret_richard);
        blockItem("turret_himars", turret_himars);
        blockItem("turret_arty", turret_arty);
    }

    private ModTurretBlocks() {}

    private static void blockItem(String name, RegistryObject<? extends Block> turret) {
        REG.blockItem(turret).tab(HbmTab.WEAPONS);
    }

    private static BlockBehaviour.Properties turretProperties(
            BlockBehaviour.Properties p, float resistance) {
        return p.strength(5.0F, resistance).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()
                .isSuffocating((state, world, pos) -> false)
                .isViewBlocking((state, world, pos) -> false);
    }

    public static void init() {}
}
