package com.hbm.items;

import dev.golem.core.dejson.Dejson;
import dev.golem.core.dejson.ItemModels;

/**
 * Item definitions of the remaining Sedna tool/PA items (handheld guns removed).
 */
public final class GunItemDeclarations {

    private static final String NS = "hbm";
    private static boolean declared;

    private GunItemDeclarations() {}

    public static void declare() {
        if (declared) return;
        declared = true;
        Dejson.item(NS, "gun_charge_thrower")
                .definition(gun("hbm:item/gun_obj_base", "charge_thrower")).oversizedInGui().register();
        Dejson.item(NS, "gun_drill")
                .definition(gun("hbm:item/gun_obj_base", "drill")).oversizedInGui().register();
        Dejson.item(NS, "gun_fireext")
                .definition(gun("hbm:item/gun_obj_base", "fireext")).oversizedInGui().register();
        Dejson.item(NS, "gun_pa_melee")
                .definition(gun("hbm:item/gun_obj_base", "pa_melee")).oversizedInGui().register();
    }

    /** An {@code hbm:gun} node: the shared base model and the weapon whose renderer draws it. */
    private static ItemModels.Custom gun(String base, String weapon) {
        return ItemModels.custom("hbm:gun").with("base", base).with("weapon", weapon);
    }
}
