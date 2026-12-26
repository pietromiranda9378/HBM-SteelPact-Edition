package com.hbm.inventory.recipes;

import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import dev.golem.core.Ids;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Dynamically registers balanced HBM Assembly Machine recipes for every active
 * SteelPact-SuperbWarfare and embedded SteelPact Vehicle Pack vehicle container
 * (from RegisterContainersEvent.CONTAINERS), plus essential maintenance tools
 * (wrench, repair_tool, crowbar).
 *
 * Uses safe reflection so HBM stays completely decoupled from superbwarfare.
 *
 * Tiers & native HBM blueprint pools:
 *   T1 (Light / Transport / Recon / Mortar) -> NO blueprint required
 *   T2 (Cold War IFV / APC / AA / MBT)      -> discover.sp_vehicle_coldwar
 *   T3 (Modern MBT / IFV / SAM / Arty)      -> secret.sp_vehicle_modern
 *   T4 (Aircraft: Helicopters & Jets)       -> secret.sp_aircraft
 */
public final class SteelPactVehicleRecipes {

    private static final String POOL_T2_COLDWAR = "discover.sp_vehicle_coldwar";
    private static final String POOL_T3_MODERN = "secret.sp_vehicle_modern";
    private static final String POOL_T4_AIRCRAFT = "secret.sp_aircraft";

    private static final Set<String> HIDDEN_SBW_VEHICLES = Set.of(
        // Duplicated by embedded vehicle pack (keeping superbwarfare:type_63)
        "superbwarfare:a_10a",
        "superbwarfare:ah_6",
        "superbwarfare:bmp_2",
        "superbwarfare:bradley",
        "superbwarfare:ju_87",
        "superbwarfare:lav_25",
        "superbwarfare:lav_ad",
        "superbwarfare:m_1a_2",
        "superbwarfare:mi_28",
        "superbwarfare:t_90a",
        "superbwarfare:tow",
        "superbwarfare:ztz_99a",
        // Futuristic / fictional / meme SBW vehicles
        "superbwarfare:annihilator",
        "superbwarfare:kv_16",
        "superbwarfare:laser_tower",
        "superbwarfare:prism_tank",
        "superbwarfare:tom_6",
        "superbwarfare:waveforce_tower",
        "superbwarfare:wheel_chair",
        "superbwarfare:yx_100"
    );

    private SteelPactVehicleRecipes() {
    }

    public static List<GenericRecipe> buildAll() {
        List<GenericRecipe> out = new ArrayList<>();
        int order = 200_000;

        // Maintenance tools (no BP required)
        addSimpleTool(out, "sp.tool.bvp_wrench", "berts_vehicle_pack:wrench", order++,
                tag("c:ingots/steel", 6), tag("c:ingots/rubber", 2));
        addSimpleTool(out, "sp.tool.sbw_crowbar", "superbwarfare:crowbar", order++,
                tag("c:ingots/steel", 4));
        addSimpleTool(out, "sp.tool.sbw_repair_tool", "superbwarfare:repair_tool", order++,
                tag("c:ingots/steel", 8), tag("c:ingots/aluminium", 4), hbm("hbm:circuit_basic", 1));

        Set<String> seen = new HashSet<>();

        // 1. Native SuperbWarfare vehicle containers (RegisterContainersEvent.CONTAINERS)
        try {
            Class<?> evtCls = Class.forName("com.atsuishio.superbwarfare.api.event.RegisterContainersEvent");
            Field containersField = evtCls.getField("CONTAINERS");
            Object val = containersField.get(null);
            if (val instanceof List<?> rawList) {
                for (Object obj : rawList) {
                    if (!(obj instanceof ItemStack containerStack) || containerStack.isEmpty()) {
                        continue;
                    }
                    CompoundTag tag = containerStack.getTag();
                    if (tag == null) continue;
                    String entityType = tag.getCompound("BlockEntityTag").getString("EntityType");
                    if (entityType == null || entityType.isEmpty()) continue;
                    if (HIDDEN_SBW_VEHICLES.contains(entityType)) continue;
                    if (!seen.add(entityType)) continue;

                    ItemStack output = containerStack.copy();
                    output.setCount(1);
                    GenericRecipe recipe = buildVehicleRecipe(entityType, output, order++);
                    if (recipe != null) {
                        out.add(recipe);
                    }
                }
            }
        } catch (Throwable ignored) {
            // superbwarfare not loaded or containers not registered yet
        }

        // 2. Embedded SteelPact Vehicle Pack (uses BvpCreativeCatalog + BvpVehicleItem, NOT RegisterContainersEvent)
        try {
            Class<?> catCls = Class.forName("com.yourname.berts_vehicle_pack.init.BvpCreativeCatalog");
            Class<?> recCls = Class.forName("com.yourname.berts_vehicle_pack.init.BvpCreativeCatalog$Category");
            Class<?> disCls = Class.forName("com.yourname.berts_vehicle_pack.init.BvpDisabledVehicles");
            Class<?> itemCls = Class.forName("com.yourname.berts_vehicle_pack.item.BvpVehicleItem");

            Method categoriesM = catCls.getMethod("categories");
            Method vehicleIdsM = recCls.getMethod("vehicleIds");
            Method isDisabledM = disCls.getMethod("isDisabled", String.class);
            Method createM = itemCls.getMethod("create", EntityType.class);

            Object rawMap = categoriesM.invoke(null);
            if (rawMap instanceof Map<?, ?> catMap) {
                for (Object catObj : catMap.values()) {
                    if (catObj == null) continue;
                    Object idsObj = vehicleIdsM.invoke(catObj);
                    if (!(idsObj instanceof List<?> rawIds)) continue;
                    for (Object rawIdObj : rawIds) {
                        if (rawIdObj == null) continue;
                        String rawId = rawIdObj.toString().trim();
                        if (rawId.isEmpty()) continue;
                        if (Boolean.TRUE.equals(isDisabledM.invoke(null, rawId))) continue;

                        String fullId = rawId.contains(":") ? rawId : ("berts_vehicle_pack:" + rawId);
                        Identifier rl = Ids.parse(fullId);
                        EntityType<?> et = BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
                        if (et == null) continue;
                        if (!seen.add(fullId)) continue;

                        Object stackObj = createM.invoke(null, et);
                        if (stackObj instanceof ItemStack vpStack && !vpStack.isEmpty()) {
                            vpStack.setCount(1);
                            GenericRecipe recipe = buildVehicleRecipe(fullId, vpStack, order++);
                            if (recipe != null) {
                                out.add(recipe);
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // Embedded vehicle pack not loaded
        }
        return out;
    }

    private static void addSimpleTool(List<GenericRecipe> out, String name, String itemId, int order, AStack... inputs) {
        Item item = BuiltInRegistries.ITEM.getOptional(Ids.parse(itemId)).orElse(null);
        if (item == null) return;
        ItemStack stack = new ItemStack(item, 1);
        GenericRecipe r = new GenericRecipe(name)
                .setup(120, 80L)
                .inputItems(inputs)
                .outputItems(stack)
                .setIcon(stack.copy());
        r.order = order;
        out.add(r);
    }

    public static int classifyTier(String entityId) {
        if (entityId == null) return 2;
        String p = entityId.toLowerCase(Locale.ROOT);
        if (isAircraft(p)) return 4;
        if (isModernHeavy(p)) return 3;
        if (isLightOrTransport(p)) return 1;
        return 2;
    }

    public static GenericRecipe buildVehicleRecipe(String entityId, ItemStack output, int order) {
        String p = entityId.toLowerCase(Locale.ROOT);
        String pool;
        int duration;
        long power;
        List<AStack> inputs = new ArrayList<>();

        if (isAircraft(p)) {
            // T4 — Helicopters & Jets
            pool = POOL_T4_AIRCRAFT;
            duration = 1600;
            power = 400L;
            inputs.add(tag("c:ingots/aluminium", 64));
            inputs.add(tag("c:ingots/aluminium", 64));
            inputs.add(tag("c:ingots/titanium", 64));
            inputs.add(tag("c:ingots/polymer", 48));
            inputs.add(hbm("hbm:motor_desh", 2));
            inputs.add(hbm("hbm:circuit_advanced", 6));
            inputs.add(hbm("hbm:circuit_controller_advanced", 4));
        } else if (isModernHeavy(p)) {
            // T3 — Modern MBT / IFV / SAM / Arty
            pool = POOL_T3_MODERN;
            duration = 1200;
            power = 300L;
            inputs.add(tag("c:ingots/steel", 64));
            inputs.add(tag("c:ingots/steel", 64));
            inputs.add(tag("c:ingots/steel", 64));
            inputs.add(tag("c:ingots/titanium", 48));
            inputs.add(tag("c:ingots/tungsten", 24));
            inputs.add(tag("c:ingots/polymer", 32));
            inputs.add(hbm("hbm:motor_desh", 2));
            inputs.add(hbm("hbm:circuit_advanced", 6));
            inputs.add(hbm("hbm:circuit_controller", 2));
        } else if (isLightOrTransport(p)) {
            // T1 — Light / Transport / Recon / Mortar (NO blueprint required)
            pool = null;
            duration = 500;
            power = 150L;
            inputs.add(tag("c:ingots/steel", 48));
            inputs.add(tag("c:ingots/aluminium", 16));
            inputs.add(tag("c:ingots/polymer", 12));
            inputs.add(hbm("hbm:motor", 1));
        } else {
            // T2 — Cold War IFV / APC / AA / MBT
            pool = POOL_T2_COLDWAR;
            duration = 800;
            power = 220L;
            inputs.add(tag("c:ingots/steel", 64));
            inputs.add(tag("c:ingots/steel", 64));
            inputs.add(tag("c:ingots/aluminium", 32));
            inputs.add(tag("c:ingots/polymer", 24));
            inputs.add(hbm("hbm:motor", 2));
            inputs.add(hbm("hbm:circuit_basic", 4));
        }

        GenericRecipe r = new GenericRecipe("sp.veh." + entityId.replace(':', '.').replace('/', '_'))
                .setup(duration, power)
                .inputItems(inputs.toArray(new AStack[0]))
                .outputItems(output)
                .setIcon(output.copy());
        // Free Blueprint Box model: no artificial family blueprintPools lock;
        // industrial HBM resource & energy costs enforce tier progression, and
        // every vehicle appears in REI/JEI/EMI when pressing R.
        r.order = order;
        return r;
    }

    private static boolean isAircraft(String p) {
        return containsAny(p,
            "heli_", "plane_", "jet_", "aircraft", "chopper", "drone", "uav",
            "f_14", "f14", "f_15", "f15", "f_16", "f16", "f_18", "f18", "f_22", "f22", "f_35", "f35",
            "f_4", "f_5", "a_10", "a10", "av_8", "av8", "harrier", "tornado", "typhoon", "eurofighter",
            "rafale", "gripen", "mirage", "su_25", "su25", "su_27", "su27", "su_30", "su30",
            "su_33", "su33", "su_34", "su34", "su_35", "su35", "su_37", "su37", "su_57", "su57",
            "mig_", "mig1", "mig2", "mig3", "j_10", "j_11", "j_16", "j_20", "jf_17", "jf17",
            "ju_87", "bf_109", "fw_190", "spitfire", "mustang", "p_51", "p_47", "il_2", "yak_",
            "b_17", "b_24", "b_25", "b_29", "b_52", "tu_95", "tu_160", "c_130", "ac_130",
            "ah_1", "ah_6", "ah_64", "apache", "uh_1", "uh_60", "ch_47", "ch_53",
            "mi_4", "mi_6", "mi_8", "mi_17", "mi_24", "mi_26", "mi_28", "mi_35",
            "ka_27", "ka_50", "ka_52", "z_9", "z_10", "z_11", "z_19", "z_20",
            "gazelle", "bo_105", "nh90", "oh_1", "as350", "lch", "tiger_heli"
        );
    }

    private static boolean isModernHeavy(String p) {
        return containsAny(p,
            "m1a", "m_1a", "abrams", "t_90", "t90", "t_80u", "t80u", "t80bvm", "t_14", "t14",
            "leopard_2", "leopard2", "challenger", "leclerc", "merkava", "ariete", "k2_", "type_10", "type10",
            "type_90", "type90", "ztz_99", "ztz99", "ztz_96", "ztz96",
            "bradley", "bmp_2m", "bmp2m", "bmp_3", "bmp3", "bmd_3", "bmd3", "bmd_4", "bmd4",
            "bmpt", "terminator", "puma", "cv90", "cv_90", "ajax", "boxer", "namer",
            "tunguska", "pantsir", "tor_", "buk", "s_300", "s300", "s_400", "s400", "patriot",
            "avenger", "adats", "lav_ad", "lavad", "crotale", "himars", "mlrs", "iskander",
            "2s19", "pzh_2000", "pzh2000", "caesar", "btr_82", "btr82"
        );
    }

    private static boolean isLightOrTransport(String p) {
        return containsAny(p,
            "truck", "humvee", "hmmwv", "jeep", "toyota", "technical", "brdm", "uaz", "gaz",
            "ural", "kamaz", "speedboat", "rhib", "boat", "bike", "motorcycle", "buggy", "atv",
            "cargo", "tractor", "kubel", "willys", "m151", "m113", "btr_40", "btr40", "btr_152",
            "ferret", "dingo", "cougar", "mrap", "mortar", "type_63", "type63", "suv", "van", "car"
        );
    }

    private static boolean containsAny(String s, String... tokens) {
        for (String t : tokens) {
            if (s.contains(t)) return true;
        }
        return false;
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
}
