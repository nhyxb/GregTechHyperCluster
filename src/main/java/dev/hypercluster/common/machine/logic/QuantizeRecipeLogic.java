package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.data.QuantizePlan;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.LoraEngravingChamberMachine;

/**
 * 0.6.5 · the fine-tuning chamber's recipe logic: stamps quantised weights.
 *
 * <p>
 * The quantise recipes ({@code hypercluster:lora_engraving/quantize_int8} and
 * {@code .../quantize_int4}) keep the source module in place (notConsumable) and consume one
 * blank carrier; this logic then stamps the settled output module with the source's whole
 * identity ({@link OpenWeightModuleItem#cloneIdentity}) plus the recipe's target quant level
 * ({@link QuantizePlan#QUANT_DATA}). The from-level in the recipe data
 * ({@link QuantizePlan#QUANT_FROM_DATA}) is enforced here as the one-way contract: a source
 * already below the recipe's from-level (e.g. an int8 module under the int4 recipe matches; an
 * fp16 source under the int4 recipe does not exist as a recipe at all) can never step back up.
 */
public class QuantizeRecipeLogic extends RecipeLogic {

    public QuantizeRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    @Override
    public void onRecipeFinish() {
        GTRecipe recipe = lastRecipe;
        ItemStack template = findTemplate();
        super.onRecipeFinish();
        if (recipe == null || template.isEmpty() || !applies(recipe)) {
            return;
        }
        String target = recipe.data.getString(QuantizePlan.QUANT_DATA);
        String from = recipe.data.getString(QuantizePlan.QUANT_FROM_DATA);
        if (target.isEmpty() || !from.equals(OpenWeightModuleItem.quant(template))) {
            // One-way contract violated at runtime (e.g. a stale recipe): leave the output
            // unstamped rather than minting a level the source did not earn.
            return;
        }
        stampQuantizedOutputs(template, target);
    }

    /** True when the finished recipe is one of the chamber's quantise recipes. */
    private static boolean applies(GTRecipe recipe) {
        return recipe.id.getNamespace().equals(dev.hypercluster.HyperCluster.MOD_ID) &&
                dev.hypercluster.common.machine.RecipeIds.name(recipe.id).startsWith("quantize_") &&
                recipe.data.contains(QuantizePlan.QUANT_DATA);
    }

    /** The open-weight module still sitting in the chamber's input slots (the source). */
    private ItemStack findTemplate() {
        if (machine instanceof LoraEngravingChamberMachine chamber) {
            return chamber.findWeightTemplate();
        }
        return ItemStack.EMPTY;
    }

    /** Stamps the target quant level onto every open-weight module the batch just exported. */
    private void stampQuantizedOutputs(ItemStack template, String target) {
        if (machine instanceof LoraEngravingChamberMachine chamber) {
            chamber.stampQuantizedWeights(template, target);
        }
    }
}
