package com.hbm.items.weapon.sedna.factory;

import com.hbm.Constants;
import com.hbm.items.ModAmmoItems;
import dev.golem.core.registry.DeferredRegister;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

/**
 * Ballistic gun catalog (handheld guns removed; ammo lookup retained for factories).
 */
public final class BallisticGunCatalog {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Constants.MOD_ID);

    private static boolean initialized;

    private BallisticGunCatalog() {}

    public static synchronized void init() {
        initialized = true;
    }

    public static Supplier<Item> ammo(String id) {
        return ModAmmoItems.ammo(id);
    }
}
