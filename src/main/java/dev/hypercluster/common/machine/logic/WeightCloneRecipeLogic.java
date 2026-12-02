package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.item.OpenWeightModuleItem;

import javax.annotation.Nullable;

/**
 * 0.6.5 · the micro burner's recipe logic: stamps the duplicated weights' identity.
 *
 * <p>
 * The clone recipe ({@code hypercluster:micro_burner/clone_open_weight_module}) consumes an
 * open-weight module as a <b>non-consumed template</b> plus one blank carrier and produces a
 * second module. A plain GT recipe cannot express "output carries the input's NBT", so this
 * logic copies the kept template's whole identity (model id, domain, precision, version, run
 * lineage — {@link OpenWeightModuleItem#cloneIdentity}) onto the freshly settled output at the
 * moment the batch finishes. Everything else behaves exactly like vanilla {@link RecipeLogic}.
 */
public class WeightCloneRecipeLogic extends RecipeLogic {

    public WeightCloneRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    @Override
    public void onRecipeFinish() {
        // The template is notConsumable, so it is still in its slot when the batch finishes;
        // find it before vanilla settles the outputs, then stamp the identity onto them.
        ItemStack template = findTemplate();
        super.onRecipeFinish();
        if (!template.isEmpty()) {
            stampClonedOutputs(template);
        }
    }

    /** The open-weight module currently in the machine's import slots, or {@code EMPTY}. */
    private ItemStack findTemplate() {
        if (machine instanceof dev.hypercluster.common.machine.MicroBurnerMachine burner) {
            return burner.findWeightTemplate();
        }
        return ItemStack.EMPTY;
    }

    /** Copies the template identity onto every open-weight module the batch just exported. */
    private void stampClonedOutputs(ItemStack template) {
        if (machine instanceof dev.hypercluster.common.machine.MicroBurnerMachine burner) {
            for (int slot = 0; slot < burner.exportItems.getSlots(); slot++) {
                ItemStack stack = burner.exportItems.getStackInSlot(slot);
                if (stack.getItem() instanceof OpenWeightModuleItem) {
                    burner.exportItems.setStackInSlot(slot,
                            OpenWeightModuleItem.cloneIdentity(template, stack));
                }
            }
        }
    }

    /** True when the finished recipe is the burner's weight-clone recipe (test-visible). */
    static boolean isCloneRecipe(@Nullable GTRecipe recipe) {
        return recipe != null && recipe.id.getPath().startsWith("clone_open_weight_module");
    }
}
