package com.hbm.inventory.recipes;

import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import dev.golem.core.Ids;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Dynamically registers balanced HBM Assembly Machine recipes for every active
 * TaCZ gun, ammo type, and attachment (skipping all debloated/hidden IDs),
 * grouped into reusable native HBM blueprint pools:
 *
 *   T1 (WW2 / surplus / basic pistols & shotguns) -> NO blueprint required
 *   T2 (Cold War / standard army platforms)       -> discover.sp_* folders
 *   T3 (Modern / SOF / anti-materiel / guided)    -> secret.sp_* folders
 *
 * Uses safe reflection so HBM stays completely decoupled from TaCZ and steelpact_tweaks.
 */
public final class SteelPactTaczRecipes {

    private static final String POOL_T2_AK = "discover.sp_ak_platform";
    private static final String POOL_T2_NATO = "discover.sp_nato_rifle";
    private static final String POOL_T2_SMG = "discover.sp_smg_coldwar";
    private static final String POOL_T2_LMG = "discover.sp_lmg_coldwar";
    private static final String POOL_T2_DMR = "discover.sp_dmr_eastern";
    private static final String POOL_T2_AT = "discover.sp_at_unguided";
    private static final String POOL_T3_MODERN = "secret.sp_modern_carbine";
    private static final String POOL_T3_AM = "secret.sp_anti_materiel";
    private static final String POOL_T3_GUIDED = "secret.sp_guided_missile";

    /** Admin/debug weapons that must never be craftable in Survival Assembly Machines. */
    private static final Set<String> NON_CRAFTABLE_GUN_IDS = Set.of(
            "cib:error"
    );

    private SteelPactTaczRecipes() {
    }

    @SuppressWarnings("unchecked")
    public static List<GenericRecipe> buildAll() {
        List<GenericRecipe> out = new ArrayList<>();
        try {
            Class<?> timelessApi = Class.forName("com.tacz.guns.api.TimelessAPI");
            Method getAllGuns = timelessApi.getMethod("getAllCommonGunIndex");
            Method getAllAmmo = timelessApi.getMethod("getAllCommonAmmoIndex");
            Method getAllAtts = timelessApi.getMethod("getAllCommonAttachmentIndex");

            Class<?> gunBuilderCls = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            Method gunCreate = gunBuilderCls.getMethod("create");
            Method gunSetId = gunBuilderCls.getMethod("setId", net.minecraft.resources.ResourceLocation.class);
            Method gunBuild = gunBuilderCls.getMethod("build");

            Class<?> ammoBuilderCls = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
            Method ammoCreate = ammoBuilderCls.getMethod("create");
            Method ammoSetId = ammoBuilderCls.getMethod("setId", net.minecraft.resources.ResourceLocation.class);
            Method ammoSetCount = ammoBuilderCls.getMethod("setCount", int.class);
            Method ammoBuild = ammoBuilderCls.getMethod("build");

            Class<?> attBuilderCls = Class.forName("com.tacz.guns.api.item.builder.AttachmentItemBuilder");
            Method attCreate = attBuilderCls.getMethod("create");
            Method attSetId = attBuilderCls.getMethod("setId", net.minecraft.resources.ResourceLocation.class);
            Method attBuild = attBuilderCls.getMethod("build");

            Set<String> hiddenGuns = loadHiddenGuns();
            Method isRemovedAmmo = loadStaticPredicate("dev.steelpact.tweaks.AmmoDebloatManager", "isRemovedAmmo");
            Method isHiddenAtt = loadStaticPredicate("dev.steelpact.tweaks.AttachmentDebloatManager", "isHiddenAttachment");

            int order = 120_000;

            // --- 1. Active TaCZ Guns ---
            Set<Map.Entry<?, ?>> guns = (Set<Map.Entry<?, ?>>) getAllGuns.invoke(null);
            List<Map.Entry<?, ?>> gunList = new ArrayList<>(guns);
            gunList.sort(Comparator.comparing(e -> String.valueOf(e.getKey())));
            for (Map.Entry<?, ?> entry : gunList) {
                Object idObj = entry.getKey();
                if (idObj == null) continue;
                String idStr = idObj.toString();
                if (hiddenGuns.contains(idStr) || NON_CRAFTABLE_GUN_IDS.contains(idStr)) continue;
                try {
                    Object b = gunCreate.invoke(null);
                    gunSetId.invoke(b, idObj);
                    ItemStack stack = (ItemStack) gunBuild.invoke(b);
                    if (stack == null || stack.isEmpty()) continue;

                    String type = readGunType(entry.getValue());
                    GenericRecipe r = buildGunRecipe(idStr, type, stack, order++);
                    if (r != null) out.add(r);
                } catch (Throwable ignored) {
                }
            }

            // --- 2. Active TaCZ Ammo ---
            Set<Map.Entry<?, ?>> ammos = (Set<Map.Entry<?, ?>>) getAllAmmo.invoke(null);
            List<Map.Entry<?, ?>> ammoList = new ArrayList<>(ammos);
            ammoList.sort(Comparator.comparing(e -> String.valueOf(e.getKey())));
            for (Map.Entry<?, ?> entry : ammoList) {
                Object idObj = entry.getKey();
                if (idObj == null) continue;
                if (checkPredicate(isRemovedAmmo, idObj)) continue;
                try {
                    String idStr = idObj.toString();
                    AmmoSpec spec = classifyAmmo(idStr);
                    Object b = ammoCreate.invoke(null);
                    ammoSetId.invoke(b, idObj);
                    ammoSetCount.invoke(b, spec.batchCount);
                    ItemStack stack = (ItemStack) ammoBuild.invoke(b);
                    if (stack == null || stack.isEmpty()) continue;

                    GenericRecipe r = new GenericRecipe("sp.ammo." + sanitize(idStr))
                            .setup(spec.duration, spec.power)
                            .inputItems(spec.inputs)
                            .outputItems(stack)
                            .setIcon(stack.copy());
                    r.order = order++;
                    out.add(r);
                } catch (Throwable ignored) {
                }
            }

            // --- 3. Active TaCZ Attachments ---
            Set<Map.Entry<?, ?>> atts = (Set<Map.Entry<?, ?>>) getAllAtts.invoke(null);
            List<Map.Entry<?, ?>> attList = new ArrayList<>(atts);
            attList.sort(Comparator.comparing(e -> String.valueOf(e.getKey())));
            for (Map.Entry<?, ?> entry : attList) {
                Object idObj = entry.getKey();
                if (idObj == null) continue;
                if (checkPredicate(isHiddenAtt, idObj)) continue;
                try {
                    String idStr = idObj.toString();
                    String attType = readAttType(entry.getValue());
                    Object b = attCreate.invoke(null);
                    attSetId.invoke(b, idObj);
                    ItemStack stack = (ItemStack) attBuild.invoke(b);
                    if (stack == null || stack.isEmpty()) continue;

                    GenericRecipe r = buildAttachmentRecipe(idStr, attType, stack, order++);
                    if (r != null) out.add(r);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
            // TaCZ not loaded or not yet indexed
        }
        return out;
    }

    private static GenericRecipe buildGunRecipe(String idStr, String type, ItemStack out, int order) {
        String p = idStr.toLowerCase(Locale.ROOT);
        String pool = null;
        int duration = 300;
        long power = 120L;
        List<AStack> inputs = new ArrayList<>();

        boolean isGuided = containsAny(p, "javelin", "igla", "stinger", "fim92", "fgm172", "fgm148", "kornet", "konkurs", "metis", "nlaw", "tow", "starstreak");
        boolean isAntiMateriel = containsAny(p, "awp", "awm", "m82", "barrett", "bfg", "ak50", "m200", "cheytac", "ntw", "ptrs", "ptrd", "dvl", "t5000", "sv98", "ax50", "m95", "vssk", "m107");
        boolean isModern = containsAny(p, "ak12", "ak15", "ak19", "mk18", "mcx", "spear", "mp7", "p90", "vector", "ash12", "ks23", "qbz191", "cz805", "bren2", "acr", "hk416", "hk417", "g28", "sa58", "scar", "mpx", "sig_", "rpk16", "m17", "m18");
        boolean isSurplus = containsAny(p, "mosin", "m9130", "kar98", "k98", "lee", "enfield", "sks", "garand", "m1_", "m1903", "m1911", "tt33", "makarov", "pm", "ppsh", "mp40", "sten", "sterling", "thompson", "m3", "luger", "p38", "nagant", "tokarev", "db_", "m1897", "m870", "toz", "svt", "avt", "mg42", "dp28", "bren", "type99", "arisaka", "mp443", "92g");

        if (isGuided) {
            pool = POOL_T3_GUIDED;
            duration = 600;
            power = 250L;
            inputs.add(tag("c:ingots/titanium", 16));
            inputs.add(tag("c:ingots/polymer", 12));
            inputs.add(hbm("hbm:circuit_advanced", 4));
            inputs.add(hbm("hbm:circuit_controller", 2));
        } else if (isAntiMateriel) {
            pool = POOL_T3_AM;
            duration = 520;
            power = 200L;
            inputs.add(tag("c:ingots/steel", 24));
            inputs.add(tag("c:ingots/titanium", 12));
            inputs.add(tag("c:ingots/tungsten", 6));
            inputs.add(tag("c:ingots/polymer", 4));
            inputs.add(hbm("hbm:circuit_basic", 2));
        } else if ("rpg".equals(type) || containsAny(p, "rpg", "at4", "m72", "law", "m79", "gl40", "gp25", "m203", "m320", "panzer")) {
            pool = POOL_T2_AT;
            duration = 320;
            power = 150L;
            inputs.add(tag("c:ingots/steel", 14));
            inputs.add(tag("c:ingots/tungsten", 4));
            inputs.add(tag("c:ingots/polymer", 4));
            inputs.add(hbm("hbm:circuit_analog", 1));
        } else if ("pistol".equals(type) || ("shotgun".equals(type) && isSurplus)) {
            pool = null; // T1 free
            duration = 160;
            power = 80L;
            inputs.add(tag("c:ingots/steel", 6));
            inputs.add(tag("c:ingots/copper", 2));
        } else if (isSurplus) {
            pool = null; // T1 free
            duration = 200;
            power = 100L;
            inputs.add(tag("c:ingots/steel", 8));
            inputs.add(tag("c:ingots/copper", 2));
        } else if (isModern) {
            pool = POOL_T3_MODERN;
            duration = 420;
            power = 180L;
            inputs.add(tag("c:ingots/steel", 14));
            inputs.add(tag("c:ingots/titanium", 8));
            inputs.add(tag("c:ingots/polymer", 10));
            inputs.add(hbm("hbm:circuit_basic", 2));
        } else if ("mg".equals(type) || containsAny(p, "rpk", "pkm", "pkp", "m249", "m240", "m60", "negev", "mg3", "rpd")) {
            pool = POOL_T2_LMG;
            duration = 380;
            power = 150L;
            inputs.add(tag("c:ingots/steel", 20));
            inputs.add(tag("c:ingots/polymer", 6));
            inputs.add(tag("c:ingots/aluminium", 4));
        } else if ("sniper".equals(type) || containsAny(p, "svd", "vss", "asval", "sr25", "mk14", "m110", "psl")) {
            pool = POOL_T2_DMR;
            duration = 360;
            power = 150L;
            inputs.add(tag("c:ingots/steel", 16));
            inputs.add(tag("c:ingots/polymer", 6));
            inputs.add(hbm("hbm:circuit_analog", 1));
        } else if ("smg".equals(type) || "shotgun".equals(type)) {
            pool = POOL_T2_SMG;
            duration = 240;
            power = 110L;
            inputs.add(tag("c:ingots/steel", 10));
            inputs.add(tag("c:ingots/polymer", 4));
            inputs.add(tag("c:ingots/copper", 2));
        } else if (containsAny(p, "ak", "vz", "saiga", "vpo", "galil", "rk", "type56", "val", "groza", "pp19", "an94", "rpk")) {
            pool = POOL_T2_AK;
            duration = 280;
            power = 120L;
            inputs.add(tag("c:ingots/steel", 12));
            inputs.add(tag("c:ingots/polymer", 4));
            inputs.add(tag("c:ingots/copper", 2));
        } else {
            pool = POOL_T2_NATO;
            duration = 280;
            power = 120L;
            inputs.add(tag("c:ingots/steel", 10));
            inputs.add(tag("c:ingots/aluminium", 6));
            inputs.add(tag("c:ingots/polymer", 6));
        }

        GenericRecipe r = new GenericRecipe("sp.gun." + sanitize(idStr))
                .setup(duration, power)
                .inputItems(inputs.toArray(new AStack[0]))
                .outputItems(out)
                .setIcon(out.copy());
        // Free Blueprint Box model: no artificial family blueprintPools lock;
        // industrial HBM resource & energy costs enforce tier progression, and
        // every weapon appears in REI/JEI/EMI when pressing R.
        r.order = order;
        return r;
    }

    private static GenericRecipe buildAttachmentRecipe(String idStr, String type, ItemStack out, int order) {
        List<AStack> inputs = new ArrayList<>();
        int duration = 120;
        long power = 80L;
        switch (type) {
            case "SCOPE" -> {
                inputs.add(tag("c:ingots/steel", 3));
                inputs.add(tag("c:ingots/polymer", 2));
                inputs.add(hbm("hbm:circuit_basic", 1));
                duration = 180;
                power = 120L;
            }
            case "MUZZLE" -> {
                inputs.add(tag("c:ingots/steel", 4));
                inputs.add(tag("c:ingots/titanium", 2));
                duration = 140;
            }
            case "STOCK" -> {
                inputs.add(tag("c:ingots/steel", 2));
                inputs.add(tag("c:ingots/polymer", 2));
            }
            case "GRIP" -> {
                inputs.add(tag("c:ingots/polymer", 2));
                inputs.add(tag("c:ingots/steel", 1));
            }
            case "LASER" -> {
                inputs.add(tag("c:ingots/polymer", 2));
                inputs.add(hbm("hbm:circuit_analog", 1));
                duration = 160;
            }
            case "EXTENDED_MAG" -> {
                inputs.add(tag("c:ingots/steel", 4));
                inputs.add(tag("c:ingots/polymer", 2));
            }
            default -> {
                inputs.add(tag("c:ingots/steel", 2));
                inputs.add(tag("c:ingots/polymer", 1));
            }
        }
        GenericRecipe r = new GenericRecipe("sp.att." + sanitize(idStr))
                .setup(duration, power)
                .inputItems(inputs.toArray(new AStack[0]))
                .outputItems(out)
                .setIcon(out.copy());
        r.order = order;
        return r;
    }

    private record AmmoSpec(int batchCount, int duration, long power, AStack[] inputs) {}

    private static AmmoSpec classifyAmmo(String idStr) {
        String p = idStr.toLowerCase(Locale.ROOT);
        if (containsAny(p, "rpg", "pg7", "og7", "tbg", "40mm", "at4", "fim92", "fgm", "javelin", "stinger", "igla", "missile", "rocket", "grenade", "vog", "m67", "m433")) {
            return new AmmoSpec(2, 160, 120L, new AStack[]{
                tag("c:ingots/steel", 6), hbm("hbm:c4", 2), tag("c:dusts/any_smokeless", 4)
            });
        }
        if (containsAny(p, "50bmg", "50_bmg", "bmg50", "127x", "12_7", "338", "408", "145x", "14_5", "20mm", "23mm")) {
            return new AmmoSpec(20, 120, 100L, new AStack[]{
                tag("c:ingots/steel", 6), tag("c:ingots/copper", 6), tag("c:ingots/tungsten", 2), tag("c:dusts/any_smokeless", 8)
            });
        }
        if (containsAny(p, "762x51", "762x54", "308", "3006", "30_06", "792", "8mm", "12g", "4ga", "20ga", "flechette", "ap20", "slug", "buck")) {
            return new AmmoSpec(40, 100, 80L, new AStack[]{
                tag("c:ingots/steel", 4), tag("c:ingots/copper", 4), tag("c:ingots/lead", 4), tag("c:dusts/any_smokeless", 6)
            });
        }
        if (containsAny(p, "9x19", "9mm", "9x18", "45acp", "45_acp", "380", "762x25", "357", "44", "10mm", "57x28", "46x30", "22lr")) {
            return new AmmoSpec(64, 80, 60L, new AStack[]{
                tag("c:ingots/steel", 2), tag("c:ingots/copper", 2), tag("c:ingots/lead", 2), tag("c:dusts/any_smokeless", 4)
            });
        }
        return new AmmoSpec(60, 90, 70L, new AStack[]{
            tag("c:ingots/steel", 3), tag("c:ingots/copper", 4), tag("c:ingots/lead", 4), tag("c:dusts/any_smokeless", 6)
        });
    }

    private static AStack tag(String id, int count) {
        TagKey<Item> tk = TagKey.create(Registries.ITEM, Ids.parse(id));
        return new TagStack(tk, count);
    }

    private static AStack hbm(String id, int count) {
        Item item = BuiltInRegistries.ITEM.getOptional(Ids.parse(id)).orElse(null);
        if (item == null) {
            return tag("c:ingots/steel", count);
        }
        return new ComparableStack(item, count);
    }

    private static boolean containsAny(String s, String... tokens) {
        for (String t : tokens) {
            if (s.contains(t)) return true;
        }
        return false;
    }

    private static String sanitize(String id) {
        return id.replace(':', '.').replace('/', '_');
    }

    private static String readGunType(Object gunIndex) {
        try {
            Object t = gunIndex.getClass().getMethod("getType").invoke(gunIndex);
            return t == null ? "rifle" : String.valueOf(t).toLowerCase(Locale.ROOT);
        } catch (Throwable ignored) {
            return "rifle";
        }
    }

    private static String readAttType(Object attIndex) {
        try {
            Object t = attIndex.getClass().getMethod("getType").invoke(attIndex);
            return t == null ? "NONE" : String.valueOf(t);
        } catch (Throwable ignored) {
            return "NONE";
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> loadHiddenGuns() {
        try {
            Class<?> cls = Class.forName("dev.steelpact.tweaks.GunDebloatManager");
            Object val = cls.getField("REMOVED_GUN_IDS").get(null);
            if (val instanceof Set<?> set) {
                return (Set<String>) set;
            }
        } catch (Throwable ignored) {
        }
        return Set.of();
    }

    private static @Nullable Method loadStaticPredicate(String className, String methodName) {
        try {
            Class<?> cls = Class.forName(className);
            return cls.getMethod(methodName, net.minecraft.resources.ResourceLocation.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean checkPredicate(@Nullable Method m, Object idObj) {
        if (m == null) return false;
        try {
            return Boolean.TRUE.equals(m.invoke(null, idObj));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
