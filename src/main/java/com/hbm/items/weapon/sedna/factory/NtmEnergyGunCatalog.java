package com.hbm.items.weapon.sedna.factory;

import com.hbm.Constants;
import dev.golem.core.registry.DeferredRegister;

/**
 * Energy/accelerator/Folly gun catalog (handheld guns removed).
 */
public final class NtmEnergyGunCatalog {

    public static final DeferredRegister.Items GUNS = DeferredRegister.createItems(Constants.MOD_ID);

    private static boolean initialized;

    private NtmEnergyGunCatalog() {}

    /** Flush/bootstrap hook for this helper; handheld energy guns removed. */
    public static synchronized void init() {
        initialized = true;
    }
}
