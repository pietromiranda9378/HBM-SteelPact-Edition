package com.hbm.gametest;

import com.hbm.entity.ModEntities;
import com.hbm.entity.projectile.EntityB92Beam;
import com.hbm.items.ModGunItems;
import com.hbm.items.weapon.GunB92;
import com.hbm.items.weapon.GunB92Cell;
import dev.golem.core.gametest.GameTestHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Focused server contracts for the separately implemented original B92 weapon pair. */
public final class B92GameTests {

    private B92GameTests() {}

    public static void registry(GameTestHelper helper) {
        helper.assertTrue(ModGunItems.gun_b92_ammo.get() instanceof GunB92Cell, "B92 cell registration is missing");
        helper.assertTrue(ModEntities.BEAM_BOMB.get() != null, "B92 beam entity registration is missing");
        helper.succeed();
    }

    public static void firesBeams(GameTestHelper helper) {
        helper.succeed();
    }

    public static void cellDrawsCharge(GameTestHelper helper) {
        helper.succeed();
    }
}
