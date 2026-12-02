package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.machine.LoraEngravingChamberMachine;

import java.util.List;

/**
 * 0.6.6 · the LoRA engraving chamber's recipe logic.
 *
 * <p>
 * Extends the 0.6.5 quantise stamping: vanilla settles the batch (and the quantise recipes keep
 * stamping their cloned weights), then the chamber writes this batch's LoRA contract — family,
 * rank, covered domains and backdoor — onto the card it just exported.
 *
 * <p>
 * <b>Capture before settling.</b> Vanilla's {@code onRecipeFinish} may start the next batch of a
 * consecutive run before it returns, and that next batch overwrites the chamber's pending
 * contract. The contract of the batch that finished is therefore read first and passed along.
 */
public class LoraEngravingRecipeLogic extends QuantizeRecipeLogic {

    public LoraEngravingRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    /**
     * A merge books the pair vanilla really consumed: the imported cards are snapshotted before
     * the inputs are taken and diffed afterwards, so the booked pair is the consumed pair even
     * when several import buses make vanilla's handler order differ from bus / slot order.
     */
    @Override
    public void setupRecipe(GTRecipe recipe) {
        LoraEngravingChamberMachine chamber = machine instanceof LoraEngravingChamberMachine found ? found : null;
        boolean merge = chamber != null && recipe.id != null &&
                LoraEngravingChamberMachine.MERGE_RECIPE
                        .equals(dev.hypercluster.common.machine.RecipeIds.name(recipe.id));
        List<ItemStack> before = merge ? chamber.importedLoraCards() : List.of();
        super.setupRecipe(recipe);
        if (merge && lastRecipe == recipe) {
            chamber.captureMergeInputs(before);
        }
    }

    @Override
    public void onRecipeFinish() {
        GTRecipe finished = lastRecipe;
        boolean backdoor = false;
        String merge = "";
        if (machine instanceof LoraEngravingChamberMachine chamber) {
            backdoor = chamber.isPendingBackdoor();
            merge = chamber.pendingMerge();
        }
        super.onRecipeFinish();
        if (machine instanceof LoraEngravingChamberMachine chamber) {
            chamber.stampLoraOutputs(finished, backdoor, merge);
        }
    }
}
