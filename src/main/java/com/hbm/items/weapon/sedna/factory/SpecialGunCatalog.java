package com.hbm.items.weapon.sedna.factory;

import com.hbm.registration.Reg;
import dev.golem.core.registry.RegistryObject;

import com.hbm.Constants;
import com.hbm.items.ModAmmoItems;
import com.hbm.items.weapon.sedna.ItemGunBaseNT;
import com.hbm.items.weapon.sedna.ItemGunBaseNT.WeaponQuality;
import com.hbm.items.weapon.sedna.impl.ItemGunStinger;
import dev.golem.core.registry.DeferredRegister;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

/**
 * Registry-owned part of the special Sedna guns.
 *
 * <p>The old game kept these rounds on two metadata items.  Their flattened registry identities are
 * declared by {@link com.hbm.items.ModAmmoItems}; this class only owns the subset of gun entries whose
 * projectile path already exists in the common engine.
 */
public final class SpecialGunCatalog {
    public static final DeferredRegister.Items GUNS = DeferredRegister.createItems(Constants.MOD_ID);

    private static boolean gunsRegistered;

    private SpecialGunCatalog() {}

    /** Explicit bootstrap hook; the guard keeps repeated common initialization harmless. */
    public static synchronized void init() {
        registerSupportedGuns();
    }

    /** Compatibility facade for existing factory configs; registration remains in ModAmmoItems. */
    public static Supplier<Item> standardAmmo(String enumName) {
        return ModAmmoItems.standardAmmo(enumName);
    }

    /** Compatibility facade for existing factory configs; registration remains in ModAmmoItems. */
    public static Supplier<Item> secretAmmo(String enumName) {
        return ModAmmoItems.secretAmmo(enumName);
    }

    /** Handheld special guns removed; only ammo helpers remain. */
    public static synchronized void registerSupportedGuns() {
        gunsRegistered = true;
    }
}
