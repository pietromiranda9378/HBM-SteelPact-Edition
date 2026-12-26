package com.hbm.module.machine;

import com.hbm.api.energymk2.IEnergyHandlerMK2;
import com.hbm.inventory.NTMItemHandler;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import com.hbm.util.BobMathUtil;
import com.hbm.inventory.recipes.AssemblyMachineRecipes;
import com.hbm.inventory.recipes.loader.GenericRecipes;
import net.minecraft.world.item.ItemStack;

/**
 * Assembler processing module (1.7.10 {@code ModuleMachineAssembler}): 12 item input slots, 1 output slot,
 * one input and one output tank; each tank is resized to {@code max(fill, 2 × recipe amount, 4,000)}.
 */
public class ModuleMachineAssembler extends ModuleMachineBase {

    private int lastPresetHash = 0;
    private GenericRecipe cachedPresetRecipe = null;

    public ModuleMachineAssembler(int index, IEnergyHandlerMK2 battery, NTMItemHandler inventory) {
        super(index, battery, inventory);
        this.inputSlots = new int[12];
        this.outputSlots = new int[1];
        this.inputTanks = new FluidTankNTM[1];
        this.outputTanks = new FluidTankNTM[1];
    }

    @Override
    public void setupTanks(GenericRecipe recipe) {
        super.setupTanks(recipe);
        if (recipe == null) return;
        for (int i = 0; i < inputTanks.length; i++) if (recipe.inputFluid != null && recipe.inputFluid.length > i)
            inputTanks[i].changeTankSize((int) BobMathUtil.max(inputTanks[i].getFill(), recipe.inputFluid[i].fill * 2L, 4_000));
        for (int i = 0; i < outputTanks.length; i++) if (recipe.outputFluid != null && recipe.outputFluid.length > i)
            outputTanks[i].changeTankSize((int) BobMathUtil.max(outputTanks[i].getFill(), recipe.outputFluid[i].fill * 2L, 4_000));
    }

    @Override
    public GenericRecipes getRecipeSet() {
        return AssemblyMachineRecipes.INSTANCE;
    }

    @Override
    public GenericRecipe getRecipe() {
        ItemStack blueprint = inventory.getStackInSlot(1);
        if (SteelPactPresetBridge.isPresetBlueprint(blueprint)) {
            int hash = blueprint.hasTag() ? blueprint.getTag().hashCode() : 0;
            if (cachedPresetRecipe == null || hash != lastPresetHash) {
                cachedPresetRecipe = SteelPactPresetBridge.buildRecipe(blueprint);
                lastPresetHash = hash;
            }
            if (cachedPresetRecipe != null) {
                return cachedPresetRecipe;
            }
        }
        return super.getRecipe();
    }

    @Override
    public void update(double speed, double power, boolean extraCondition, ItemStack blueprint) {
        if (SteelPactPresetBridge.isPresetBlueprint(blueprint)) {
            this.recipe = SteelPactPresetBridge.PRESET_RECIPE_NAME;
        } else {
            if (SteelPactPresetBridge.PRESET_RECIPE_NAME.equals(this.recipe)) {
                this.recipe = "null";
                this.cachedPresetRecipe = null;
                this.lastPresetHash = 0;
            }
            GenericRecipe cur = super.getRecipe();
            if (SteelPactPresetBridge.requiresBlueprint(cur) && !SteelPactPresetBridge.matchesRequiredBlueprint(cur, blueprint)) {
                this.didProcess = false;
                this.progress = 0D;
                this.recipe = "null";
                return;
            }
        }
        super.update(speed, power, extraCondition, blueprint);
    }

    public ModuleMachineAssembler itemInput(int from) {
        for (int i = 0; i < inputSlots.length; i++) inputSlots[i] = from + i;
        return this;
    }

    public ModuleMachineAssembler itemOutput(int slot) {
        outputSlots[0] = slot;
        return this;
    }

    public ModuleMachineAssembler fluidInput(FluidTankNTM a) { inputTanks[0] = a; return this; }
    public ModuleMachineAssembler fluidOutput(FluidTankNTM a) { outputTanks[0] = a; return this; }
}
