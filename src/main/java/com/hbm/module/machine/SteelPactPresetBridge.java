package com.hbm.module.machine;

import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import dev.golem.core.Ids;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * SteelPact Edition bridge allowing HBM's Assembly Machine to accept
 * {@code steelpact_tweaks:preset_blueprint} directly in template slot 1.
 *
 * Uses safe reflection so HBM stays completely decoupled from steelpact_tweaks/tacz.
 * Automatically merges base-weapon cost + every attachment cost into a dynamic
 * {@link GenericRecipe} and outputs the ready-made configured weapon (with all
 * attachments + national designation/origin NBT intact).
 */
public final class SteelPactPresetBridge {

    public static final String PRESET_RECIPE_NAME = "sp_preset";
    private static final String PRESET_ITEM_ID = "steelpact_tweaks:preset_blueprint";

    private static volatile boolean initialized;
    private static volatile boolean available;
    private static Method buildGunMethod;
    private static Method getGunIdMethod;
    private static Method getAttachmentsMethod;
    private static Method isVehicleMethod;
    private static Method getVehicleIdMethod;
    private static Method buildVehicleMethod;

    private SteelPactPresetBridge() {
    }

    private static void ensureInit() {
        if (initialized) return;
        synchronized (SteelPactPresetBridge.class) {
            if (initialized) return;
            try {
                Class<?> cls = Class.forName("dev.steelpact.tweaks.armorer.PresetBlueprintItem");
                buildGunMethod = cls.getMethod("buildGunFromBlueprint", ItemStack.class);
                getGunIdMethod = cls.getMethod("getGunId", ItemStack.class);
                getAttachmentsMethod = cls.getMethod("getAttachments", ItemStack.class);
                isVehicleMethod = cls.getMethod("isVehicleBlueprint", ItemStack.class);
                getVehicleIdMethod = cls.getMethod("getVehicleId", ItemStack.class);
                buildVehicleMethod = cls.getMethod("buildVehicleContainerFromBlueprint", ItemStack.class);
                available = true;
            } catch (Throwable t) {
                available = false;
            }
            initialized = true;
        }
    }

    public static boolean isPresetBlueprint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && PRESET_ITEM_ID.equals(key.toString());
    }

    public static @Nullable GenericRecipe buildRecipe(ItemStack blueprint) {
        if (!isPresetBlueprint(blueprint)) return null;
        ensureInit();
        if (!available) return null;

        try {
            if (Boolean.TRUE.equals(isVehicleMethod.invoke(null, blueprint))) {
                Object vehIdObj = getVehicleIdMethod.invoke(null, blueprint);
                if (vehIdObj == null) return null;
                ItemStack vehOut = (ItemStack) buildVehicleMethod.invoke(null, blueprint);
                if (vehOut == null || vehOut.isEmpty()) return null;
                GenericRecipe vr = com.hbm.inventory.recipes.SteelPactVehicleRecipes
                        .buildVehicleRecipe(vehIdObj.toString(), vehOut.copy(), 0);
                if (vr != null) {
                    vr.blueprintPools = null;
                }
                return vr;
            }
            Object gunIdObj = getGunIdMethod.invoke(null, blueprint);
            if (gunIdObj == null) return null;
            ItemStack outputGun = (ItemStack) buildGunMethod.invoke(null, blueprint);
            if (outputGun == null || outputGun.isEmpty()) return null;

            String gunPath = gunIdObj.toString().toLowerCase(java.util.Locale.ROOT);
            Map<String, Integer> costs = new LinkedHashMap<>();

            // Base weapon cost (realistic industrial tiers)
            if (gunPath.contains("pistol") || gunPath.contains("glock") || gunPath.contains("mp443")
                    || gunPath.contains("1911") || gunPath.contains("92g") || gunPath.contains("deagle")
                    || gunPath.contains("tt") || gunPath.contains("pm")) {
                add(costs, "c:ingots/steel", 6);
                add(costs, "c:ingots/polymer", 2);
            } else if (gunPath.contains("rpg") || gunPath.contains("javelin") || gunPath.contains("igla")
                    || gunPath.contains("stinger") || gunPath.contains("fim92") || gunPath.contains("fgm")) {
                add(costs, "c:ingots/steel", 16);
                add(costs, "c:ingots/titanium", 6);
                add(costs, "c:ingots/polymer", 6);
                add(costs, "hbm:circuit_advanced", 2);
            } else if (gunPath.contains("rpk") || gunPath.contains("pkm") || gunPath.contains("m249")
                    || gunPath.contains("m240") || gunPath.contains("m60") || gunPath.contains("mg")) {
                add(costs, "c:ingots/steel", 22);
                add(costs, "c:ingots/polymer", 8);
                add(costs, "c:ingots/titanium", 4);
                add(costs, "hbm:circuit_basic", 1);
            } else if (gunPath.contains("awp") || gunPath.contains("awm") || gunPath.contains("m82")
                    || gunPath.contains("bfg") || gunPath.contains("ak50") || gunPath.contains("m200")
                    || gunPath.contains("sv98") || gunPath.contains("dvl") || gunPath.contains("sniper")) {
                add(costs, "c:ingots/steel", 18);
                add(costs, "c:ingots/titanium", 6);
                add(costs, "c:ingots/polymer", 4);
                add(costs, "hbm:circuit_basic", 2);
            } else if (gunPath.contains("svd") || gunPath.contains("sks") || gunPath.contains("sr25")
                    || gunPath.contains("mk14") || gunPath.contains("m110")) {
                add(costs, "c:ingots/steel", 16);
                add(costs, "c:ingots/polymer", 6);
                add(costs, "c:ingots/titanium", 2);
                add(costs, "hbm:circuit_basic", 1);
            } else if (gunPath.contains("mp5") || gunPath.contains("mp7") || gunPath.contains("p90")
                    || gunPath.contains("pp19") || gunPath.contains("ump") || gunPath.contains("vector")
                    || gunPath.contains("m870") || gunPath.contains("spas") || gunPath.contains("saiga")
                    || gunPath.contains("mp153")) {
                add(costs, "c:ingots/steel", 10);
                add(costs, "c:ingots/polymer", 4);
                add(costs, "c:ingots/copper", 2);
            } else {
                // Standard rifle / carbine
                add(costs, "c:ingots/steel", 14);
                add(costs, "c:ingots/polymer", 6);
                add(costs, "c:ingots/copper", 2);
            }

            // Sum per-attachment cost dynamically
            int attCount = 0;
            Object attMapObj = getAttachmentsMethod.invoke(null, blueprint);
            if (attMapObj instanceof Map<?, ?> attMap) {
                for (Map.Entry<?, ?> e : attMap.entrySet()) {
                    if (e.getKey() == null || e.getValue() == null) continue;
                    String slot = e.getKey().toString();
                    attCount++;
                    switch (slot) {
                        case "SCOPE" -> {
                            add(costs, "c:ingots/steel", 3);
                            add(costs, "c:ingots/polymer", 2);
                            add(costs, "hbm:circuit_basic", 1);
                        }
                        case "MUZZLE" -> {
                            add(costs, "c:ingots/steel", 4);
                            add(costs, "c:ingots/titanium", 2);
                        }
                        case "STOCK" -> {
                            add(costs, "c:ingots/steel", 2);
                            add(costs, "c:ingots/polymer", 2);
                        }
                        case "GRIP" -> add(costs, "c:ingots/polymer", 2);
                        case "LASER" -> {
                            add(costs, "c:ingots/polymer", 2);
                            add(costs, "hbm:circuit_analog", 1);
                        }
                        case "EXTENDED_MAG" -> {
                            add(costs, "c:ingots/steel", 4);
                            add(costs, "c:ingots/polymer", 2);
                        }
                        default -> add(costs, "c:ingots/steel", 2);
                    }
                }
            }

            List<AStack> inputs = new ArrayList<>();
            for (Map.Entry<String, Integer> e : costs.entrySet()) {
                if (inputs.size() >= 12) break;
                String key = e.getKey();
                int count = e.getValue();
                if (key.startsWith("hbm:")) {
                    Item item = BuiltInRegistries.ITEM.getOptional(Ids.parse(key)).orElse(null);
                    if (item != null) {
                        inputs.add(new com.hbm.inventory.RecipesCommon.ComparableStack(item, count));
                    }
                } else {
                    TagKey<Item> tag = TagKey.create(Registries.ITEM, Ids.parse(key));
                    inputs.add(new TagStack(tag, count));
                }
            }

            GenericRecipe recipe = new GenericRecipe(PRESET_RECIPE_NAME);
            recipe.setup(200 + attCount * 60, 150L);
            recipe.inputItems(inputs.toArray(new AStack[0]));
            recipe.outputItems(outputGun.copy());
            recipe.setIcon(outputGun.copy());
            return recipe;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void add(Map<String, Integer> map, String key, int amount) {
        map.merge(key, amount, Integer::sum);
    }
}
