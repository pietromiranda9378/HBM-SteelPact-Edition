package com.hbm.items;

import com.hbm.Constants;
import com.hbm.creativetabs.HbmTab;
import com.hbm.creativetabs.ModTabs;
import com.hbm.items.weapon.GunB92Cell;
import com.hbm.items.weapon.sedna.ItemGunBaseNT;
import com.hbm.items.weapon.sedna.factory.NtmToolGunCatalog;
import com.hbm.items.weapon.sedna.factory.XFactoryPA;
import com.hbm.items.weapon.sedna.impl.ItemGunDrill;
import com.hbm.registration.Presets;
import com.hbm.registration.Reg;
import com.hbm.sound.ModGunSounds;
import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;

/**
 * The Sedna gun registry (handheld weapons removed; ammo cell, tools and power-armour controllers retained).
 */
public final class ModGunItems {

    private ModGunItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Constants.MOD_ID);
    private static final Reg REG = Reg.of(ITEMS);

    static {
        // GunCatalogue touches this class before registry flush; sound declarations remain deferred.
        ModGunSounds.init();
    }

    public static final RegistryObject<GunB92Cell> gun_b92_ammo = REG.item("gun_b92_ammo",
            props -> new GunB92Cell(props), p -> p).transform(Presets.sprite("hbm:items/gun_b92_ammo_alt"));

    public static final RegistryObject<ItemGunBaseNT> gun_fireext = NtmToolGunCatalog.gun_fireext;
    public static final RegistryObject<ItemGunDrill> gun_drill = NtmToolGunCatalog.gun_drill;
    public static final RegistryObject<XFactoryPA.ItemGunPA> gun_pa_melee = NtmToolGunCatalog.gun_pa_melee;
    public static final RegistryObject<XFactoryPA.ItemGunPA> gun_pa_ranged = NtmToolGunCatalog.gun_pa_ranged;
    public static final RegistryObject<ItemGunBaseNT> gun_charge_thrower = NtmToolGunCatalog.gun_charge_thrower;

    static {
        ModTabs.addTo(HbmTab.WEAPONS, gun_b92_ammo);
        ModTabs.addTo(HbmTab.WEAPONS, gun_fireext);
        ModTabs.addTo(HbmTab.WEAPONS, gun_drill);
        ModTabs.addTo(HbmTab.WEAPONS, gun_pa_melee);
        ModTabs.addTo(HbmTab.WEAPONS, gun_pa_ranged);
        ModTabs.addTo(HbmTab.WEAPONS, gun_charge_thrower);
    }

    public static void init() {}
}
