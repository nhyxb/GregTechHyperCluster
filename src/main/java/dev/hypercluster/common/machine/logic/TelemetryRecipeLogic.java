package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.machine.TelemetryMachine;

import javax.annotation.Nullable;

/**
 * P04/0.2 settlement logic for the own telemetry demonstration machines on GTCEu 7.4.0.
 *
 * <p>
 * Verbatim copy of {@code RecipeLogic#onRecipeFinish()} from GTCEu 7.4.0 with ONE addition:
 * the previously-ignored result of {@code handleRecipeIO(lastRecipe, IO.OUT)} is captured, and a
 * telemetry log is deposited only when the batch's outputs actually settled into the machine AND
 * the recipe is a whitelisted regular hypercluster recipe. This excludes, by construction:
 * output jams (IO.OUT fails, products dropped), interrupts (onRecipeFinish never runs), power loss
 * mid-run, idle time and recipes without regular outputs.
 *
 * <p>
 * Counting is per successfully settled batch; see TelemetryMachineTests/DataWorkshopTests
 * acceptance coverage.
 */
public class TelemetryRecipeLogic extends RecipeLogic {

    public TelemetryRecipeLogic(TelemetryMachine machine) {
        super(machine);
    }

    @Override
    public void onRecipeFinish() {
        // === GTCEu 7.4.0 RecipeLogic#onRecipeFinish, augmented (see class doc) ===
        machine.afterWorking();
        if (lastRecipe != null) {
            runAttempt = 0;
            runDelay = 0;
            consecutiveRecipes++;

            // --- HyperCluster addition: precise telemetry settlement ---
            boolean outputsSettled = handleRecipeIO(lastRecipe, IO.OUT).isSuccess();
            boolean whitelisted = isSupportedTelemetryRecipe(lastRecipe);
            if (outputsSettled && whitelisted) {
                ((TelemetryMachine) machine.self()).depositTelemetryLogs(1);
            }
            // --- end addition ---

            // Don't ready the next recipe after finish if suspend is set
            // so that the modifiers won't be applied until re-starting.
            if (suspendAfterFinish) {
                setStatus(Status.SUSPEND);
                consecutiveRecipes = 0;
                progress = 0;
                duration = 0;
                isActive = false;
                // Force a recipe recheck.
                lastRecipe = null;
                return;
            }
            if (machine.alwaysTryModifyRecipe()) {
                if (lastOriginRecipe != null) {
                    var modified = machine.fullModifyRecipe(lastOriginRecipe.copy());
                    if (modified == null) {
                        markLastRecipeDirty();
                    } else {
                        lastRecipe = modified;
                    }
                } else {
                    markLastRecipeDirty();
                }
            }
            // try it again
            var recipeCheck = checkRecipe(lastRecipe);
            if (!recipeDirty && recipeCheck.isSuccess()) {
                setupRecipe(lastRecipe);
            } else {
                setStatus(Status.IDLE);
                // 7.4.0 also assigns the private `waitingReason` here for GUI display only;
                // it is not reachable from a subclass and has no logical effect on settlement.
                if (recipeCheck.io() != IO.IN || recipeCheck.capability() == EURecipeCapability.CAP) {
                    // waiting reason intentionally omitted (private field upstream).
                }
                consecutiveRecipes = 0;
                progress = 0;
                duration = 0;
                isActive = false;
            }
        }
    }

    /**
     * Whitelist for telemetry accounting: the recipe must be defined by this addon and must
     * declare at least one regular (non-chanced) item output. Output settlement is additionally
     * required at every call site above.
     */
    public static boolean isSupportedTelemetryRecipe(GTRecipe recipe) {
        if (recipe == null || recipe.id == null) return false;
        if (!HyperCluster.MOD_ID.equals(recipe.id.getNamespace())) return false;
        return recipe.getOutputContents(ItemRecipeCapability.CAP).stream()
                .anyMatch(content -> content.chance >= content.maxChance && content.chance > 0);
    }

    /**
     * 0.6.6 · a circuit #3 LoRA recipe's listed by-product chance is the <i>rank-I single
     * domain</i> figure. The card actually inserted scales it: a higher rank raises it, a merged
     * card keeps only {@value LoraCardItem#MERGED_FACTOR} of the rank bonus, a backdoored card
     * half of it. The base recipe is never modified — the scaling is applied to a copy at output
     * time, so a run resumed from {@code lastRecipe} can never be scaled twice.
     */
    @Override
    protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
        if (io == IO.OUT && recipe.id != null && HyperCluster.MOD_ID.equals(recipe.id.getNamespace()) &&
                dev.hypercluster.common.machine.RecipeIds.name(recipe.id).endsWith("_lora")) {
            ItemStack card = insertedLoraCard();
            if (!card.isEmpty()) {
                recipe = scaleChances(recipe, LoraCardItem.relativeChancePercent(card));
            }
        }
        return super.handleRecipeIO(recipe, io);
    }

    /** The (not consumed) LoRA card sitting in the machine's import slots, or {@code EMPTY}. */
    @Nullable
    protected ItemStack insertedLoraCard() {
        if (machine.self() instanceof SimpleTieredMachine tiered) {
            for (int slot = 0; slot < tiered.importItems.getSlots(); slot++) {
                ItemStack stack = tiered.importItems.getStackInSlot(slot);
                if (stack.getItem() instanceof LoraCardItem) {
                    return stack;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** A copy of {@code recipe} whose chanced outputs roll at {@code percent}% of the listed chance. */
    static GTRecipe scaleChances(GTRecipe recipe, int percent) {
        if (percent <= 0 || percent == 100) {
            return recipe;
        }
        GTRecipe copy = recipe.copy();
        copy.outputs.replaceAll((capability, contents) -> contents.stream()
                .map(content -> scaleChance(content, percent)).toList());
        return copy;
    }

    private static Content scaleChance(Content content, int percent) {
        if (content.chance <= 0 || content.chance >= content.maxChance) {
            return content; // regular outputs and zero-chance entries are none of the card's business
        }
        // Stay inside the chanced group: a boosted by-product tops out one notch below certain.
        int chance = (int) Math.min(content.maxChance - 1L, (long) content.chance * percent / 100L);
        return new Content(content.content, chance, content.maxChance, content.tierChanceBoost);
    }
}
