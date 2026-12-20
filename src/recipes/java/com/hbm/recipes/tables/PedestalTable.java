package com.hbm.recipes.tables;

import com.hbm.inventory.recipes.PedestalRecipes;
import com.hbm.inventory.recipes.PedestalRecipes.Input;
import com.hbm.inventory.recipes.PedestalRecipes.PedestalExtraCondition;
import com.hbm.inventory.recipes.PedestalRecipes.PedestalRecipe;
import com.hbm.inventory.recipes.PedestalRecipes.Row;
import dev.golem.core.world.RecipeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 1.7 {@code PedestalRecipes.registerDefaults}. Rows name their items by id (the row type holds ids), so 1.7's
 * {@code new ComparableStack(item, n)} and {@code new OreDictStack(MAT.shape(), n)} read {@code i("hbm:item", n)} and
 * {@code i("#c:shapes/material", n)}; {@code null} is a pedestal that must stay empty.
 */
public final class PedestalTable extends RecipeSource<Row> {

    // 1.7 weapon_mod_special metadata SCOPE / SILENCER / FURNITURE_BLACK, items of their own
    private static final String SCOPE = "hbm:weapon_mod_special_scope";
    private static final String SILENCER = "hbm:weapon_mod_special_silencer";
    private static final String FURNITURE_BLACK = "hbm:weapon_mod_special_furniture_black";

    public PedestalTable() {
        super(PedestalRecipes.TABLE.table);
    }

    @Override
    protected void registerDefaults() {
        register(new PedestalRecipe("hbm:ammo_secret_folly_sm", 1,
                i("#c:ingots/starmetal"), i("hbm:powder_magic"), i("#c:ingots/starmetal"),
                i("hbm:powder_magic"), i("hbm:chunk_ore_moonstone"), i("hbm:powder_magic"),
                i("#c:ingots/starmetal"), i("hbm:powder_magic"), i("#c:ingots/starmetal"))
                .extra(PedestalExtraCondition.FULL_MOON).set(1));
        register(new PedestalRecipe("hbm:ammo_secret_folly_nuke", 1,
                i("#c:ingots/starmetal"), i("hbm:powder_magic"), i("#c:ingots/starmetal"),
                i("hbm:powder_magic"), i("hbm:ammo_standard_nuke_high", 4), i("hbm:powder_magic"),
                i("#c:ingots/starmetal"), i("hbm:powder_magic"), i("#c:ingots/starmetal"))
                .extra(PedestalExtraCondition.FULL_MOON).set(1));
        register(new PedestalRecipe("hbm:ammo_secret_p35_800", 5,
                null, null, null,
                null, i("hbm:item_secret_aberrator"), null,
                null, null, null).set(1));
        register(new PedestalRecipe("hbm:ammo_secret_p35_800_bl", 10,
                null, null, null,
                null, i("hbm:item_secret_aberrator", 3), null,
                null, null, null).set(1));
    }

    /** 1.7 {@code register(recipe)}; the id is the output's item name. */
    private void register(PedestalRecipe recipe) {
        List<Optional<Input>> grid = new ArrayList<>();
        for (Input input : recipe.input) grid.add(Optional.ofNullable(input));
        register(recipe.output.substring(recipe.output.indexOf(':') + 1),
                new Row(recipe.output, recipe.outputCount, grid, recipe.extra, recipe.recipeSet, nextOrder()));
    }

    private static Input i(String id) { return new Input(id, 1); }
    private static Input i(String id, int count) { return new Input(id, count); }
}
