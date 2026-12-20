package com.hbm.items.weapon.sedna.factory;

import com.hbm.items.ModGunItems;
import com.hbm.items.weapon.sedna.ItemGunBaseNT;
import com.hbm.items.weapon.sedna.hud.HUDComponentAmmoCounter;
import com.hbm.items.weapon.sedna.hud.HUDComponentDurabilityBar;
import com.hbm.items.weapon.sedna.hud.IHUDComponent;
import java.util.function.Supplier;

/** Client-only source catalogue for explicit Sedna HUD component assignment. */
public final class GunFactoryClient {
    public static final HUDComponentDurabilityBar HUD_COMPONENT_DURABILITY = new HUDComponentDurabilityBar();
    public static final HUDComponentDurabilityBar HUD_COMPONENT_DURABILITY_MIRROR = new HUDComponentDurabilityBar(true);
    public static final HUDComponentAmmoCounter HUD_COMPONENT_AMMO = new HUDComponentAmmoCounter(0);
    public static final HUDComponentAmmoCounter HUD_COMPONENT_AMMO_MIRROR = new HUDComponentAmmoCounter(0).mirror();
    public static final HUDComponentAmmoCounter HUD_COMPONENT_AMMO_NOCOUNTER = new HUDComponentAmmoCounter(0).noCounter();
    public static final HUDComponentAmmoCounter HUD_COMPONENT_AMMO_SECOND = new HUDComponentAmmoCounter(1);

    private static boolean initialized;

    private GunFactoryClient() {}

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        hud(ModGunItems.gun_fireext, 0, HUD_COMPONENT_DURABILITY, HUD_COMPONENT_AMMO);
        hud(ModGunItems.gun_charge_thrower, 0, HUD_COMPONENT_DURABILITY, HUD_COMPONENT_AMMO);
    }

    private static void hud(Supplier<? extends ItemGunBaseNT> item, int config,
            IHUDComponent... components) {
        item.get().getConfig(null, config).hud(components);
    }
}
