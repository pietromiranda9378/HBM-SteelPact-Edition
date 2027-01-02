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

    private static volatile boolean revisionResolved;
    private static volatile Method getAllGunsMethod;
    private static volatile Method getAllAmmoMethod;
    private static volatile Method getAllAttsMethod;

    private SteelPactTaczRecipes() {
    }

    /** Fast revision hash of live TaCZ index sizes so AssemblyMachineRecipes rebuilds after late sync. */
    public static long catalogRevision() {
        if (!revisionResolved) {
            synchronized (SteelPactTaczRecipes.class) {
                if (!revisionResolved) {
                    try {
                        Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
                        getAllGunsMethod = api.getMethod("getAllCommonGunIndex");
                        getAllAmmoMethod = api.getMethod("getAllCommonAmmoIndex");
                        getAllAttsMethod = api.getMethod("getAllCommonAttachmentIndex");
                    } catch (Throwable ignored) {
                        getAllGunsMethod = null;
                        getAllAmmoMethod = null;
                        getAllAttsMethod = null;
                    }
                    revisionResolved = true;
                }
            }
        }
        try {
            int g = getAllGunsMethod != null ? ((Set<?>) getAllGunsMethod.invoke(null)).size() : 0;
            int a = getAllAmmoMethod != null ? ((Set<?>) getAllAmmoMethod.invoke(null)).size() : 0;
            int t = getAllAttsMethod != null ? ((Set<?>) getAllAttsMethod.invoke(null)).size() : 0;
            return (g * 1009L + a) * 1009L + t;
        } catch (Throwable ignored) {
            return 0L;
        }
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
            int gunCount = 0;
            int ammoCount = 0;
            int attCount = 0;
            int gunSkipped = 0;
            Throwable firstError = null;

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
                    if (stack == null || stack.isEmpty()) {
                        gunSkipped++;
                        continue;
                    }

                    String type = readGunType(entry.getValue());
                    GenericRecipe r = buildGunRecipe(idStr, type, stack, order++);
                    if (r != null) {
                        out.add(r);
                        gunCount++;
                    }
                } catch (Throwable t) {
                    gunSkipped++;
                    if (firstError == null) firstError = t;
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
                    ammoCount++;
                } catch (Throwable t) {
                    if (firstError == null) firstError = t;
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
                    if (r != null) {
                        out.add(r);
                        attCount++;
                    }
                } catch (Throwable t) {
                    if (firstError == null) firstError = t;
                }
            }
            com.hbm.Constants.LOG.info(
                    "[HBM-SteelPact] Built {} TaCZ Assembly recipes (guns={}, skipped={}, ammo={}, attachments={})",
                    out.size(), gunCount, gunSkipped, ammoCount, attCount);
            if (firstError != null) {
                com.hbm.Constants.LOG.warn("[HBM-SteelPact] First error while building TaCZ Assembly recipes: {}",
                        firstError.toString());
            }
        } catch (Throwable t) {
            com.hbm.Constants.LOG.warn("[HBM-SteelPact] TaCZ Assembly recipes unavailable: {}", t.toString());
        }
        return out;
    }

    private static GenericRecipe buildGunRecipe(String idStr, String type, ItemStack out, int order) {
        SteelPactGunRecipeCatalog.GunRecipeSpec spec = SteelPactGunRecipeCatalog.getBaseGunSpec(idStr, type);
        Map<String, Integer> costMap = SteelPactGunRecipeCatalog.computeBaseCostMap(idStr, type);
        List<AStack> inputs = SteelPactGunRecipeCatalog.toAStacks(costMap);

        GenericRecipe r = new GenericRecipe("sp.gun." + sanitize(idStr))
                .setup(spec.duration(), spec.power())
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
        Map<String, Integer> costMap = SteelPactGunRecipeCatalog.getAttachmentCosts(type, idStr);
        List<AStack> inputs = SteelPactGunRecipeCatalog.toAStacks(costMap);
        int duration = 120;
        long power = 80L;
        if ("SCOPE".equalsIgnoreCase(type)) {
            duration = 180;
            power = 120L;
        } else if ("MUZZLE".equalsIgnoreCase(type)) {
            duration = 140;
        } else if ("LASER".equalsIgnoreCase(type)) {
            duration = 160;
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
