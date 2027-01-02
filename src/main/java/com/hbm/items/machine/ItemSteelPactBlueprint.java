package com.hbm.items.machine;

import com.hbm.items.ModMachineItems;
import com.hbm.items.ModelState;
import com.hbm.inventory.recipes.SteelPactVehicleRecipes;
import dev.golem.core.world.CompatItem;
import dev.golem.core.world.CompatTooltipContext;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jspecify.annotations.Nullable;

/**
 * Native HBM blueprint item for SteelPact weapons (stock & edited presets) and vehicles.
 *
 * Uses the exact same NBT contract as legacy {@code steelpact_tweaks:preset_blueprint}
 * ({@code Kind}, {@code GunId}, {@code VehicleId}, {@code Tier}, {@code BaseName},
 * {@code Designation}, {@code Origin}, {@code Attachments}) for seamless compatibility.
 */
public class ItemSteelPactBlueprint extends CompatItem implements ModelState {

    public static final String NBT_KIND = "Kind";
    public static final String KIND_GUN = "gun";
    public static final String KIND_VEHICLE = "vehicle";

    public static final String NBT_GUN_ID = "GunId";
    public static final String NBT_VEHICLE_ID = "VehicleId";
    public static final String NBT_TIER = "Tier";
    public static final String NBT_BASE_NAME = "BaseName";
    public static final String NBT_DESIGNATION = "Designation";
    public static final String NBT_ORIGIN = "Origin";
    public static final String NBT_ATTACHMENTS = "Attachments";

    private static final int MAX_SHOWN_ATTACHMENTS = 4;

    public ItemSteelPactBlueprint(Properties properties) {
        super(properties);
    }

    /**
     * Visual HBM blueprint sprite variant via {@code hbm:model_state}:
     * 0 = default royal blue blueprint, 1 = royal blue (standard gun),
     * 2 = red & black secret (ground vehicle), 3 = tactical emerald (edited gun with attachments),
     * 4 = aerospace amber/gold (aircraft: planes & helicopters).
     */
    @Override
    public int modelState(ItemStack stack) {
        if (isVehicleBlueprint(stack)) {
            return SteelPactVehicleRecipes.isAircraft(getVehicleId(stack)) ? 4 : 2;
        }
        if (isGunBlueprint(stack)) {
            return getAttachmentsRaw(stack).isEmpty() ? 1 : 3;
        }
        return 0;
    }

    public static ItemStack createGunBlueprint(String gunId,
                                               @Nullable String baseName,
                                               @Nullable String designation,
                                               @Nullable String origin,
                                               @Nullable Map<String, String> attachments) {
        ItemStack stack = new ItemStack(ModMachineItems.steelpact_blueprint.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(NBT_KIND, KIND_GUN);
        tag.putString(NBT_GUN_ID, gunId == null ? "" : gunId.trim());
        if (baseName != null && !baseName.isBlank()) {
            tag.putString(NBT_BASE_NAME, baseName.trim());
        }
        if (designation != null && !designation.isBlank()) {
            tag.putString(NBT_DESIGNATION, designation.trim());
        }
        if (origin != null && !origin.isBlank()) {
            tag.putString(NBT_ORIGIN, origin.trim());
        }
        CompoundTag attTag = new CompoundTag();
        if (attachments != null) {
            for (Map.Entry<String, String> e : attachments.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                String k = e.getKey().trim();
                String v = e.getValue().trim();
                if (!k.isEmpty() && !v.isEmpty() && !"NONE".equalsIgnoreCase(k)) {
                    attTag.putString(k, v);
                }
            }
        }
        tag.put(NBT_ATTACHMENTS, attTag);
        return stack;
    }

    public static ItemStack createVehicleBlueprint(String vehicleId,
                                                   @Nullable String baseName,
                                                   int tier,
                                                   @Nullable String origin) {
        ItemStack stack = new ItemStack(ModMachineItems.steelpact_blueprint.get());
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(NBT_KIND, KIND_VEHICLE);
        tag.putString(NBT_VEHICLE_ID, vehicleId == null ? "" : vehicleId.trim());
        tag.putInt(NBT_TIER, Math.max(1, Math.min(5, tier)));
        if (baseName != null && !baseName.isBlank()) {
            tag.putString(NBT_BASE_NAME, baseName.trim());
        }
        if (origin != null && !origin.isBlank()) {
            tag.putString(NBT_ORIGIN, origin.trim());
        }
        return stack;
    }

    public static String getKind(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        CompoundTag tag = stack.getTag();
        String k = tag.getString(NBT_KIND);
        if (!k.isEmpty()) return k;
        if (!tag.getString(NBT_VEHICLE_ID).isEmpty()) return KIND_VEHICLE;
        return !tag.getString(NBT_GUN_ID).isEmpty() ? KIND_GUN : "";
    }

    public static boolean isVehicleBlueprint(@Nullable ItemStack stack) {
        return KIND_VEHICLE.equals(getKind(stack)) && !getVehicleId(stack).isEmpty();
    }

    public static boolean isGunBlueprint(@Nullable ItemStack stack) {
        return KIND_GUN.equals(getKind(stack)) && !getGunId(stack).isEmpty();
    }

    public static String getGunId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(NBT_GUN_ID);
    }

    public static String getVehicleId(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(NBT_VEHICLE_ID);
    }

    public static int getTier(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        return stack.getTag().getInt(NBT_TIER);
    }

    public static String getBaseName(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(NBT_BASE_NAME);
    }

    public static String getDesignation(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(NBT_DESIGNATION);
    }

    public static String getOrigin(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(NBT_ORIGIN);
    }

    public static Map<String, String> getAttachmentsRaw(@Nullable ItemStack stack) {
        Map<String, String> map = new LinkedHashMap<>();
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return map;
        CompoundTag attTag = stack.getTag().getCompound(NBT_ATTACHMENTS);
        for (String key : attTag.getAllKeys()) {
            String val = attTag.getString(key);
            if (val != null && !val.isBlank() && !"NONE".equalsIgnoreCase(key)) {
                map.put(key, val);
            }
        }
        return map;
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isVehicleBlueprint(stack)) {
            String base = getBaseName(stack);
            if (base.isBlank()) base = getVehicleId(stack);
            ChatFormatting color = SteelPactVehicleRecipes.isAircraft(getVehicleId(stack))
                    ? ChatFormatting.GOLD
                    : ChatFormatting.RED;
            return Component.literal("Blueprint: " + base).withStyle(color);
        }
        if (isGunBlueprint(stack)) {
            String des = getDesignation(stack);
            String label = !des.isBlank() ? des : getBaseName(stack);
            if (label.isBlank()) label = getGunId(stack);
            MutableComponent name = Component.literal("Blueprint: " + label).withStyle(ChatFormatting.AQUA);
            if (!getAttachmentsRaw(stack).isEmpty()) {
                name.append(Component.literal(" [Editado]").withStyle(ChatFormatting.GREEN));
            }
            return name;
        }
        return super.getName(stack);
    }

    @Override
    protected void appendCompatHoverText(ItemStack stack, CompatTooltipContext context,
                                         List<Component> tooltip, TooltipFlag flag) {
        if (isVehicleBlueprint(stack)) {
            int tier = getTier(stack);
            String origin = getOrigin(stack);
            String meta = (tier > 0 ? ("Tier " + tier) : "Ve\u00edculo")
                    + (origin.isBlank() ? "" : (" \u2022 " + origin));
            tooltip.add(Component.literal(meta).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal(getVehicleId(stack)).withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("Coloque no slot 1 da Assembly Machine (HBM).").withStyle(ChatFormatting.DARK_AQUA));
            return;
        }
        if (!isGunBlueprint(stack)) {
            tooltip.add(Component.literal("Emita uma blueprint na Caixa de Blueprints.").withStyle(ChatFormatting.GRAY));
            return;
        }
        String base = getBaseName(stack);
        if (base.isBlank()) base = getGunId(stack);
        String origin = getOrigin(stack);
        String line = origin.isBlank()
                ? ("Base: " + base)
                : ("Base: " + base + " \u2022 Origem: " + origin);
        tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));

        Map<String, String> atts = getAttachmentsRaw(stack);
        if (atts.isEmpty()) {
            tooltip.add(Component.literal("Config: Padr\u00e3o").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Acess\u00f3rios: " + atts.size() + " instalado(s)").withStyle(ChatFormatting.YELLOW));
            int shown = 0;
            for (Map.Entry<String, String> e : atts.entrySet()) {
                if (shown >= MAX_SHOWN_ATTACHMENTS) break;
                String shortAtt = e.getValue();
                int colon = shortAtt.indexOf(':');
                if (colon >= 0 && colon + 1 < shortAtt.length()) {
                    shortAtt = shortAtt.substring(colon + 1);
                }
                tooltip.add(Component.literal("  \u2022 " + slotLabel(e.getKey()) + ": " + shortAtt)
                        .withStyle(ChatFormatting.GRAY));
                shown++;
            }
            if (atts.size() > shown) {
                tooltip.add(Component.literal("  ... e mais " + (atts.size() - shown))
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        tooltip.add(Component.literal("Assembly Machine (HBM) ou Bancada (Editar Armamento).").withStyle(ChatFormatting.DARK_AQUA));
    }

    private static String slotLabel(String slot) {
        return switch (slot == null ? "" : slot.toUpperCase(Locale.ROOT)) {
            case "SCOPE" -> "Mira";
            case "MUZZLE" -> "Cano";
            case "STOCK" -> "Coronha";
            case "GRIP" -> "Grip";
            case "LASER" -> "Laser";
            case "EXTENDED_MAG" -> "Pente";
            default -> slot;
        };
    }
}
