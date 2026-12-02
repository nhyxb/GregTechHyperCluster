package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.logic.WeightCloneRecipeLogic;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;

/**
 * 0.6.5 · the HV Micro Burner with the weight-clone contract.
 *
 * <p>
 * Identical to a plain {@link SimpleTieredMachine} except that when the finished recipe is the
 * clone recipe, the freshly settled open-weight module inherits the whole identity of the
 * template module still sitting in the import slots (model id, domain, precision, version, run
 * lineage — {@link OpenWeightModuleItem#cloneIdentity}). No Mixin: this is a plain subclass
 * wired through GT's own {@code createRecipeLogic} extension point.
 */
public class MicroBurnerMachine extends SimpleTieredMachine {

    public MicroBurnerMachine(IMachineBlockEntity holder, int tier, Int2IntFunction tankScalingFunction,
                              Object... args) {
        super(holder, tier, tankScalingFunction, args);
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new WeightCloneRecipeLogic(this);
    }

    /** The open-weight module still sitting in the import slots (the clone template). */
    public ItemStack findWeightTemplate() {
        for (int slot = 0; slot < importItems.getSlots(); slot++) {
            ItemStack stack = importItems.getStackInSlot(slot);
            if (stack.getItem() instanceof OpenWeightModuleItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
