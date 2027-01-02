package com.hbm.inventory.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.inventory.RecipesCommon.AStack;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.inventory.RecipesCommon.TagStack;
import dev.golem.core.Ids;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Single source of truth for SteelPact TaCZ gun base recipes (loaded from
 * {@code /data/hbm/steelpact/gun_recipes.json}, exported by SteelPact Arsenal Classifier)
 * and unified per-attachment material increments.
 *
 * Used simultaneously by:
 * - {@link SteelPactTaczRecipes} (Assembly Machine catalog recipes)
 * - {@link com.hbm.module.machine.SteelPactPresetBridge} (dynamic blueprint recipes & UI cost previews)
 */
public final class SteelPactGunRecipeCatalog {

    private static final String RESOURCE_PATH = "/data/hbm/steelpact/gun_recipes.json";
    private static final int MAX_ASSEMBLY_INPUT_SLOTS = 12;

    public record IngredientEntry(String id, int count) {
    }

    public record GunRecipeSpec(int duration, long power, List<IngredientEntry> inputs) {
    }

    private static final Map<String, String> TAG_DISPLAY_ITEMS = Map.ofEntries(
            Map.entry("#c:ingots/steel", "hbm:ingot_steel"),
            Map.entry("#c:ingots/iron", "minecraft:iron_ingot"),
            Map.entry("#c:ingots/aluminium", "hbm:ingot_aluminium"),
            Map.entry("#c:ingots/titanium", "hbm:ingot_titanium"),
            Map.entry("#c:ingots/tungsten", "hbm:ingot_tungsten"),
            Map.entry("#c:ingots/copper", "minecraft:copper_ingot"),
            Map.entry("#c:ingots/gold", "minecraft:gold_ingot"),
            Map.entry("#c:ingots/polymer", "hbm:ingot_polymer"),
            Map.entry("#c:ingots/rubber", "hbm:ingot_rubber"),
            Map.entry("#minecraft:planks", "minecraft:oak_planks"),
            Map.entry("#c:glass_blocks", "minecraft:glass")
    );

    private static volatile boolean loaded = false;
    private static Map<String, GunRecipeSpec> gunSpecs = Collections.emptyMap();

    private SteelPactGunRecipeCatalog() {
    }

    private static void ensureLoaded() {
        if (loaded) return;
        synchronized (SteelPactGunRecipeCatalog.class) {
            if (loaded) return;
            Map<String, GunRecipeSpec> map = new LinkedHashMap<>();
            try (InputStream is = SteelPactGunRecipeCatalog.class.getResourceAsStream(RESOURCE_PATH)) {
                if (is != null) {
                    JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
                    JsonObject recipes = root.getAsJsonObject("recipes");
                    if (recipes != null) {
                        for (Map.Entry<String, JsonElement> entry : recipes.entrySet()) {
                            String gunId = entry.getKey().trim().toLowerCase(Locale.ROOT);
                            JsonObject obj = entry.getValue().getAsJsonObject();
                            int duration = obj.has("duration") ? obj.get("duration").getAsInt() : 240;
                            long power = obj.has("power") ? obj.get("power").getAsLong() : 110L;
                            List<IngredientEntry> inputs = new ArrayList<>();
                            JsonArray arr = obj.getAsJsonArray("input_items");
                            if (arr != null) {
                                for (JsonElement el : arr) {
                                    JsonObject inp = el.getAsJsonObject();
                                    String ing = inp.has("ingredient") ? inp.get("ingredient").getAsString().trim() : "";
                                    int count = inp.has("count") ? inp.get("count").getAsInt() : 0;
                                    if (!ing.isEmpty() && count > 0) {
                                        inputs.add(new IngredientEntry(normalizeId(ing), count));
                                    }
                                }
                            }
                            if (!inputs.isEmpty()) {
                                map.put(gunId, new GunRecipeSpec(duration, power, List.copyOf(inputs)));
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Keep empty map and fall back gracefully to base-material heuristics
            }
            gunSpecs = Collections.unmodifiableMap(map);
            loaded = true;
        }
    }

    public static int size() {
        ensureLoaded();
        return gunSpecs.size();
    }

    public static GunRecipeSpec getBaseGunSpec(String gunId, @Nullable String fallbackType) {
        ensureLoaded();
        if (gunId != null) {
            String key = gunId.trim().toLowerCase(Locale.ROOT);
            GunRecipeSpec found = gunSpecs.get(key);
            if (found != null) {
                return found;
            }
        }
        return buildFallbackGunSpec(gunId, fallbackType);
    }

    private static GunRecipeSpec buildFallbackGunSpec(@Nullable String gunId, @Nullable String fallbackType) {
        String p = gunId == null ? "" : gunId.toLowerCase(Locale.ROOT);
        String t = fallbackType == null ? "" : fallbackType.toLowerCase(Locale.ROOT);
        List<IngredientEntry> inputs = new ArrayList<>();
        int duration = 260;
        long power = 110L;

        if ("pistol".equals(t) || containsAny(p, "pistol", "glock", "1911", "makarov", "revolver", "deagle")) {
            duration = 160;
            power = 80L;
            inputs.add(new IngredientEntry("#c:ingots/steel", 6));
            inputs.add(new IngredientEntry("#c:ingots/copper", 2));
        } else if ("mg".equals(t) || containsAny(p, "rpk", "pkm", "m249", "m240", "m60", "mg")) {
            duration = 380;
            power = 150L;
            inputs.add(new IngredientEntry("#c:ingots/steel", 20));
            inputs.add(new IngredientEntry("#c:ingots/polymer", 6));
            inputs.add(new IngredientEntry("#c:ingots/aluminium", 4));
        } else if ("sniper".equals(t) || containsAny(p, "awp", "awm", "m82", "barrett", "svd", "sniper")) {
            duration = 360;
            power = 140L;
            inputs.add(new IngredientEntry("#c:ingots/steel", 16));
            inputs.add(new IngredientEntry("#c:ingots/polymer", 4));
            inputs.add(new IngredientEntry("#c:glass_blocks", 1));
        } else if ("smg".equals(t) || "shotgun".equals(t)) {
            duration = 220;
            power = 100L;
            inputs.add(new IngredientEntry("#c:ingots/steel", 10));
            inputs.add(new IngredientEntry("#c:ingots/polymer", 4));
            inputs.add(new IngredientEntry("#c:ingots/copper", 2));
        } else {
            inputs.add(new IngredientEntry("#c:ingots/steel", 12));
            inputs.add(new IngredientEntry("#c:ingots/polymer", 6));
            inputs.add(new IngredientEntry("#c:ingots/copper", 2));
        }
        return new GunRecipeSpec(duration, power, List.copyOf(inputs));
    }

    /**
     * Unified attachment material cost map used by both individual attachment Assembly recipes
     * and edited weapon blueprints.
     */
    public static Map<String, Integer> getAttachmentCosts(String slotName, @Nullable String attachmentId) {
        Map<String, Integer> costs = new LinkedHashMap<>();
        String slot = slotName == null ? "" : slotName.trim().toUpperCase(Locale.ROOT);
        switch (slot) {
            case "SCOPE" -> {
                add(costs, "#c:ingots/steel", 3);
                add(costs, "#c:ingots/polymer", 2);
                add(costs, "#c:glass_blocks", 1);
                add(costs, "hbm:circuit_basic", 1);
            }
            case "MUZZLE" -> {
                add(costs, "#c:ingots/steel", 4);
                add(costs, "#c:ingots/titanium", 2);
            }
            case "STOCK" -> {
                add(costs, "#c:ingots/steel", 2);
                add(costs, "#c:ingots/polymer", 2);
            }
            case "GRIP" -> {
                add(costs, "#c:ingots/polymer", 2);
                add(costs, "#c:ingots/steel", 1);
            }
            case "LASER" -> {
                add(costs, "#c:ingots/polymer", 2);
                add(costs, "hbm:circuit_analog", 1);
            }
            case "EXTENDED_MAG" -> {
                add(costs, "#c:ingots/steel", 4);
                add(costs, "#c:ingots/polymer", 2);
            }
            default -> {
                add(costs, "#c:ingots/steel", 2);
                add(costs, "#c:ingots/polymer", 1);
            }
        }
        return costs;
    }

    public static Map<String, Integer> computeBaseCostMap(String gunId, @Nullable String fallbackType) {
        GunRecipeSpec spec = getBaseGunSpec(gunId, fallbackType);
        Map<String, Integer> map = new LinkedHashMap<>();
        for (IngredientEntry e : spec.inputs()) {
            add(map, e.id(), e.count());
        }
        return map;
    }

    public static Map<String, Integer> computeAttachmentDeltaMap(@Nullable Map<String, String> attachments) {
        Map<String, Integer> delta = new LinkedHashMap<>();
        if (attachments == null || attachments.isEmpty()) {
            return delta;
        }
        for (Map.Entry<String, String> e : attachments.entrySet()) {
            if (e.getKey() == null || e.getValue() == null || e.getValue().isBlank()) continue;
            String slot = e.getKey().trim();
            if ("NONE".equalsIgnoreCase(slot)) continue;
            Map<String, Integer> attCost = getAttachmentCosts(slot, e.getValue());
            for (Map.Entry<String, Integer> c : attCost.entrySet()) {
                add(delta, c.getKey(), c.getValue());
            }
        }
        return delta;
    }

    public static Map<String, Integer> computeTotalCostMap(String gunId,
                                                           @Nullable String fallbackType,
                                                           @Nullable Map<String, String> attachments) {
        Map<String, Integer> total = computeBaseCostMap(gunId, fallbackType);
        Map<String, Integer> delta = computeAttachmentDeltaMap(attachments);
        for (Map.Entry<String, Integer> e : delta.entrySet()) {
            add(total, e.getKey(), e.getValue());
        }
        return total;
    }

    public static List<AStack> toAStacks(Map<String, Integer> costMap) {
        List<AStack> inputs = new ArrayList<>();
        for (Map.Entry<String, Integer> e : costMap.entrySet()) {
            int remaining = e.getValue();
            String id = normalizeId(e.getKey());
            while (remaining > 0 && inputs.size() < MAX_ASSEMBLY_INPUT_SLOTS) {
                int chunk = Math.min(64, remaining);
                if (id.startsWith("#")) {
                    String tagId = id.substring(1);
                    TagKey<Item> tag = TagKey.create(Registries.ITEM, Ids.parse(tagId));
                    inputs.add(new TagStack(tag, chunk));
                } else {
                    Item item = BuiltInRegistries.ITEM.getOptional(Ids.parse(id)).orElse(null);
                    if (item != null && item != Items.AIR) {
                        inputs.add(new ComparableStack(item, chunk));
                    } else {
                        TagKey<Item> fallback = TagKey.create(Registries.ITEM, Ids.parse("c:ingots/steel"));
                        inputs.add(new TagStack(fallback, chunk));
                    }
                }
                remaining -= chunk;
            }
            if (inputs.size() >= MAX_ASSEMBLY_INPUT_SLOTS) {
                break;
            }
        }
        return inputs;
    }

    public static Item resolveDisplayItem(String id) {
        if (id == null || id.isBlank()) return Items.AIR;
        String norm = normalizeId(id);
        String mapped = TAG_DISPLAY_ITEMS.get(norm);
        if (mapped != null) {
            Item item = BuiltInRegistries.ITEM.getOptional(Ids.parse(mapped)).orElse(null);
            if (item != null && item != Items.AIR) {
                return item;
            }
        }
        if (norm.startsWith("#")) {
            String tagId = norm.substring(1);
            TagKey<Item> tag = TagKey.create(Registries.ITEM, Ids.parse(tagId));
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                Item item = holder.value();
                if (item != null && item != Items.AIR) {
                    return item;
                }
            }
            return Items.AIR;
        }
        return BuiltInRegistries.ITEM.getOptional(Ids.parse(norm)).orElse(Items.AIR);
    }

    public static List<ItemStack> toDisplayStacks(Map<String, Integer> costMap) {
        List<ItemStack> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : costMap.entrySet()) {
            int count = e.getValue();
            if (count <= 0) continue;
            Item item = resolveDisplayItem(e.getKey());
            if (item != null && item != Items.AIR) {
                ItemStack stack = new ItemStack(item, count);
                out.add(stack);
            }
        }
        return out;
    }

    public static String normalizeId(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("#")) {
            return s;
        }
        if (s.startsWith("c:") || s.startsWith("forge:") || s.startsWith("minecraft:planks")) {
            return "#" + s;
        }
        return s;
    }

    private static void add(Map<String, Integer> map, String key, int amount) {
        if (key == null || key.isBlank() || amount <= 0) return;
        map.merge(normalizeId(key), amount, Integer::sum);
    }

    private static boolean containsAny(String s, String... tokens) {
        for (String t : tokens) {
            if (s.contains(t)) return true;
        }
        return false;
    }
}
