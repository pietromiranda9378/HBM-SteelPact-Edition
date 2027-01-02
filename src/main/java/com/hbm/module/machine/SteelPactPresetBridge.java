package com.hbm.module.machine;

import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagIngredient;
import com.hbm.inventory.recipes.SteelPactGunRecipeCatalog;
import com.hbm.inventory.recipes.SteelPactVehicleRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.items.machine.ItemSteelPactBlueprint;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * SteelPact Edition bridge allowing HBM's Assembly Machine to accept native
 * {@code hbm:steelpact_blueprint} (and legacy {@code steelpact_tweaks:preset_blueprint})
 * directly in template slot 1.
 *
 * Uses safe reflection ONLY to construct the final TaCZ gun / SBW vehicle container
 * ItemStack so HBM remains decoupled from TaCZ and SuperbWarfare.
 *
 * Also exposes public UI cost preview queries consumed by the Blueprint Box
 * and "Editar Armamento" screens inside {@code steelpact_tweaks}.
 */
public final class SteelPactPresetBridge {

    public static final String PRESET_RECIPE_NAME = "sp_preset";
    public static final String NATIVE_BLUEPRINT_ID = "hbm:steelpact_blueprint";
    private static final String LEGACY_PRESET_ITEM_ID = "steelpact_tweaks:preset_blueprint";

    private static volatile boolean initialized;
    private static volatile boolean available;
    private static Method buildGunMethod;
    private static Method buildVehicleMethod;
    private static final Map<String, ItemStack> REQUIRED_BP_CACHE = new ConcurrentHashMap<>();

    private SteelPactPresetBridge() {
    }

    private static void ensureInit() {
        if (initialized) return;
        synchronized (SteelPactPresetBridge.class) {
            if (initialized) return;
            try {
                Class<?> cls = Class.forName("dev.steelpact.tweaks.armorer.PresetBlueprintItem");
                buildGunMethod = cls.getMethod("buildGunFromBlueprint", ItemStack.class);
                buildVehicleMethod = cls.getMethod("buildVehicleContainerFromBlueprint", ItemStack.class);
                available = true;
            } catch (Throwable t) {
                available = false;
            }
            initialized = true;
        }
    }

    /** Fast O(1) check used per-frame by recipe viewer draw() and machine validation. */
    public static boolean requiresBlueprint(@Nullable GenericRecipe recipe) {
        if (recipe == null || recipe.name == null) return false;
        return recipe.name.startsWith("sp.gun.") || recipe.name.startsWith("sp.veh.");
    }

    /**
     * Builds (and caches) the native {@code hbm:steelpact_blueprint} required for any
     * {@code sp.gun.*} or {@code sp.veh.*} Assembly Machine recipe.
     * Used by JEI/REI/EMI via {@code JEIGenericRecipeHandler}.
     */
    public static @Nullable ItemStack createRequiredBlueprint(@Nullable GenericRecipe recipe) {
        if (!requiresBlueprint(recipe)) return null;
        ItemStack cached = REQUIRED_BP_CACHE.get(recipe.name);
        if (cached != null) {
            return cached.isEmpty() ? null : cached.copy();
        }
        if (recipe.outputItem == null || recipe.outputItem.length == 0) {
            return null;
        }
        ItemStack out = recipe.outputItem[0];
        if (out == null || out.isEmpty() || !out.hasTag()) {
            return null;
        }
        try {
            ItemStack bp = ItemStack.EMPTY;
            CompoundTag tag = out.getTag();
            String baseName = "";
            try {
                baseName = out.getHoverName().getString();
            } catch (Throwable ignored) {
                baseName = "";
            }
            if (recipe.name.startsWith("sp.gun.")) {
                String gunIdStr = tag.getString("GunId");
                if (!gunIdStr.isEmpty()) {
                    String safeName = (baseName == null || baseName.isBlank()) ? gunIdStr : baseName;
                    bp = ItemSteelPactBlueprint.createGunBlueprint(gunIdStr, safeName, "", "", null);
                }
            } else if (recipe.name.startsWith("sp.veh.")) {
                String vehIdStr = tag.getCompound("BlockEntityTag").getString("EntityType");
                if (vehIdStr.isEmpty()) {
                    vehIdStr = tag.getCompound("BvpVehicle").getString("EntityType");
                }
                if (!vehIdStr.isEmpty()) {
                    String safeName = (baseName == null || baseName.isBlank()) ? vehIdStr : baseName;
                    int tier = SteelPactVehicleRecipes.classifyTier(vehIdStr);
                    bp = ItemSteelPactBlueprint.createVehicleBlueprint(vehIdStr, safeName, tier, "");
                }
            }
            if (bp != null && !bp.isEmpty()) {
                REQUIRED_BP_CACHE.put(recipe.name, bp.copy());
                return bp;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Enforces in the Assembly Machine that {@code sp.gun.*} and {@code sp.veh.*} recipes
     * actually have their matching SteelPact blueprint NBT in slot 1 (accepts both native
     * {@code hbm:steelpact_blueprint} and legacy {@code steelpact_tweaks:preset_blueprint}).
     */
    public static boolean matchesRequiredBlueprint(@Nullable GenericRecipe recipe, @Nullable ItemStack blueprint) {
        if (!requiresBlueprint(recipe)) return true;
        if (!isPresetBlueprint(blueprint)) return false;
        if (recipe.outputItem == null || recipe.outputItem.length == 0) return false;
        ItemStack out = recipe.outputItem[0];
        if (out == null || out.isEmpty() || !out.hasTag()) return false;
        try {
            CompoundTag outTag = out.getTag();
            if (recipe.name.startsWith("sp.gun.")) {
                if (ItemSteelPactBlueprint.isVehicleBlueprint(blueprint)) return false;
                String bpGunId = ItemSteelPactBlueprint.getGunId(blueprint);
                String expected = outTag.getString("GunId");
                return !bpGunId.isEmpty() && !expected.isEmpty() && expected.equals(bpGunId);
            }
            if (recipe.name.startsWith("sp.veh.")) {
                if (!ItemSteelPactBlueprint.isVehicleBlueprint(blueprint)) return false;
                String bpVehId = ItemSteelPactBlueprint.getVehicleId(blueprint);
                String expected = outTag.getCompound("BlockEntityTag").getString("EntityType");
                if (expected.isEmpty()) {
                    expected = outTag.getCompound("BvpVehicle").getString("EntityType");
                }
                return !bpVehId.isEmpty() && !expected.isEmpty() && expected.equals(bpVehId);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isPresetBlueprint(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof ItemSteelPactBlueprint) return true;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null) return false;
        String id = key.toString();
        return NATIVE_BLUEPRINT_ID.equals(id) || LEGACY_PRESET_ITEM_ID.equals(id);
    }

    public static @Nullable GenericRecipe buildRecipe(ItemStack blueprint) {
        if (!isPresetBlueprint(blueprint)) return null;
        ensureInit();
        if (!available) return null;

        try {
            if (ItemSteelPactBlueprint.isVehicleBlueprint(blueprint)) {
                String vehId = ItemSteelPactBlueprint.getVehicleId(blueprint);
                if (vehId.isEmpty()) return null;
                ItemStack vehOut = (ItemStack) buildVehicleMethod.invoke(null, blueprint);
                if (vehOut == null || vehOut.isEmpty()) return null;
                GenericRecipe vr = SteelPactVehicleRecipes.buildVehicleRecipe(vehId, vehOut.copy(), 0);
                if (vr != null) {
                    vr.blueprintPools = null;
                }
                return vr;
            }

            String gunId = ItemSteelPactBlueprint.getGunId(blueprint);
            if (gunId.isEmpty()) return null;
            ItemStack outputGun = (ItemStack) buildGunMethod.invoke(null, blueprint);
            if (outputGun == null || outputGun.isEmpty()) return null;

            Map<String, String> rawAtts = ItemSteelPactBlueprint.getAttachmentsRaw(blueprint);
            SteelPactGunRecipeCatalog.GunRecipeSpec baseSpec = SteelPactGunRecipeCatalog.getBaseGunSpec(gunId, null);
            Map<String, Integer> costs = SteelPactGunRecipeCatalog.computeTotalCostMap(gunId, null, rawAtts);
            List<AStack> inputs = SteelPactGunRecipeCatalog.toAStacks(costs);

            int attCount = rawAtts.size();
            GenericRecipe recipe = new GenericRecipe(PRESET_RECIPE_NAME);
            recipe.setup(baseSpec.duration() + attCount * 60, baseSpec.power() + attCount * 15L);
            recipe.inputItems(inputs.toArray(new AStack[0]));
            recipe.outputItems(outputGun.copy());
            recipe.setIcon(outputGun.copy());
            return recipe;
        } catch (Throwable t) {
            return null;
        }
    }

    // -------------------------------------------------------------------------
    // Public UI cost query helpers (called via reflection by steelpact_tweaks)
    // -------------------------------------------------------------------------

    /** Total display material stacks for a gun + optional attachment map (slot -> attachmentId). */
    public static List<ItemStack> getGunCostStacks(String gunId, @Nullable Map<String, String> attachments) {
        return SteelPactGunRecipeCatalog.toDisplayStacks(
                SteelPactGunRecipeCatalog.computeTotalCostMap(gunId, null, attachments));
    }

    /** Base display material stacks for a stock gun (no attachments). */
    public static List<ItemStack> getGunBaseCostStacks(String gunId) {
        return SteelPactGunRecipeCatalog.toDisplayStacks(
                SteelPactGunRecipeCatalog.computeBaseCostMap(gunId, null));
    }

    /** Additional display material stacks added by the given attachment map (slot -> attachmentId). */
    public static List<ItemStack> getAttachmentDeltaStacks(@Nullable Map<String, String> attachments) {
        return SteelPactGunRecipeCatalog.toDisplayStacks(
                SteelPactGunRecipeCatalog.computeAttachmentDeltaMap(attachments));
    }

    /** Total merged display material stacks for a vehicle recipe (e.g. 3x64 steel -> 192 ingot_steel). */
    public static List<ItemStack> getVehicleCostStacks(String vehicleId) {
        if (vehicleId == null || vehicleId.isBlank()) {
            return List.of();
        }
        GenericRecipe vr = SteelPactVehicleRecipes.buildVehicleRecipe(vehicleId, ItemStack.EMPTY, 0);
        if (vr == null || vr.inputItem == null || vr.inputItem.length == 0) {
            return List.of();
        }
        Map<Item, Integer> merged = new LinkedHashMap<>();
        for (AStack a : vr.inputItem) {
            if (a == null || a.stacksize <= 0) continue;
            Item item = Items.AIR;
            if (a instanceof TagIngredient ti && ti.tag != null) {
                item = SteelPactGunRecipeCatalog.resolveDisplayItem("#" + ti.tag.location());
            } else if (a instanceof ComparableStack cs && cs.item != null) {
                item = cs.item;
            } else {
                ItemStack disp = a.getDisplayStack();
                if (disp != null && !disp.isEmpty()) {
                    item = disp.getItem();
                }
            }
            if (item != null && item != Items.AIR) {
                merged.merge(item, a.stacksize, Integer::sum);
            }
        }
        List<ItemStack> out = new ArrayList<>(merged.size());
        for (Map.Entry<Item, Integer> e : merged.entrySet()) {
            if (e.getValue() > 0) {
                out.add(new ItemStack(e.getKey(), e.getValue()));
            }
        }
        return out;
    }
}
