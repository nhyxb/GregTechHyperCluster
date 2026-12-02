package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.machine.RedTeamSandboxMachine;

/**
 * 0.6.6 · the red-team sandbox's recipe logic.
 *
 * <p>
 * Plain GT recipes cannot express "the output carries the input's NBT" or "this batch pays Tokens
 * and may trip a ban", so the sandbox settles those itself around vanilla's settlement:
 *
 * <ul>
 * <li><b>LoRA patch</b> ({@code patch_*_lora_card}): the exported card is the consumed card with
 * its backdoor removed.</li>
 * <li><b>Certification</b> ({@code certify_module_c/b/a}): the exported weights are a certified
 * copy of the module kept as a template in the import bus.</li>
 * <li><b>Jailbreak mining</b> ({@code jailbreak_mining[_card]}): the round's Tokens were held
 * when it started; a finished round settles the hold and rolls the 429 ban, an interrupted one
 * releases the hold exactly once.</li>
 * </ul>
 *
 * <p>
 * The batch's contract is read <b>before</b> vanilla settles: a consecutive run may start the
 * next batch inside {@code super.onRecipeFinish()} and overwrite the sandbox's pending state.
 */
public class RedTeamRecipeLogic extends RecipeLogic {

    public RedTeamRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    @Override
    public void onRecipeFinish() {
        GTRecipe finished = lastRecipe;
        String patch = "";
        ItemStack template = ItemStack.EMPTY;
        if (machine instanceof RedTeamSandboxMachine sandbox) {
            patch = sandbox.pendingPatch();
            template = sandbox.findWeightTemplate();
        }
        super.onRecipeFinish();
        if (machine instanceof RedTeamSandboxMachine sandbox) {
            sandbox.settleRedTeamBatch(finished, patch, template);
        }
    }

    @Override
    public void interruptRecipe() {
        super.interruptRecipe();
        if (machine instanceof RedTeamSandboxMachine sandbox) {
            sandbox.abandonRedTeamBatch();
        }
    }

    @Override
    public void inValid() {
        super.inValid();
        if (machine instanceof RedTeamSandboxMachine sandbox) {
            sandbox.abandonRedTeamBatch();
        }
    }
}
