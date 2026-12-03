package dev.hypercluster.common.machine.logic;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HighPurityDatasetItem;
import dev.hypercluster.common.item.SyntheticDatasetItem;

/**
 * 0.6.6 · the data scrubbing tower's recipe logic: poisoned samples.
 *
 * <p>
 * A scrubbed batch has a low probability ({@value #POISON_ONE_IN} by default) of mixing in
 * <b>poisoned samples</b>: the high-purity dataset the batch exports then carries
 * {@link HighPurityDatasetItem#POISON_TAG} and is flagged in its tooltip. Nothing else about the
 * batch changes — but a LoRA card engraved from such a dataset without a red-team scan first
 * carries a controllable backdoor (see {@link LoraCardItem}). The red-team sandbox cleans the
 * dataset.
 *
 * <p>
 * The flag is written at the moment the outputs are produced: the dataset content of a copy of
 * the recipe is swapped for its poisoned twin, and the copy is settled instead. GT's output
 * settlement is all-or-nothing (it checks room for every potential output before writing), so a
 * flagged dataset that would not fit simply falls back to the clean batch — a poisoned roll can
 * never lose a batch. The base recipe is never modified.
 */
public class ScrubbingRecipeLogic extends RecipeLogic {

    /** One batch in this many mixes poisoned samples. */
    public static final int POISON_ONE_IN = 8;

    /**
     * This tower's poison rate (one batch in {@code n}; 0 never poisons, 1 always does). It is
     * <b>per machine</b>, never a global: GameTests run in parallel inside one batch and a static
     * knob would leak the pinned rate into a sibling test's tower.
     */
    private int poisonOneIn = POISON_ONE_IN;

    public ScrubbingRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
    }

    /** This tower's poison rate. */
    public int poisonOneIn() {
        return poisonOneIn;
    }

    /** Overrides this tower's poison rate (GameTests pin it to 0 or 1). */
    public void setPoisonOneIn(int oneIn) {
        this.poisonOneIn = Math.max(0, oneIn);
    }

    /**
     * True for the tower's scrub recipes ({@code data_scrubbing/scrub_<domain>_telemetry_log}).
     * Matched on the recipe <b>name</b>: GT prefixes the type path into the id (see
     * {@link dev.hypercluster.common.machine.RecipeIds}).
     */
    public static boolean isScrubRecipe(GTRecipe recipe) {
        if (recipe == null) {
            return false;
        }
        String name = dev.hypercluster.common.machine.RecipeIds.name(recipe.id);
        return HyperCluster.MOD_ID.equals(recipe.id == null ? "" : recipe.id.getNamespace()) &&
                name.startsWith("scrub_") && name.endsWith("_telemetry_log");
    }

    /**
     * 0.6.8 · true for the watermark wash ({@code data_scrubbing/wash_watermark}): watermarked
     * synthetic data in, the scrubbed variant of the same training domain out.
     */
    public static boolean isWashRecipe(GTRecipe recipe) {
        return recipe != null &&
                dev.hypercluster.common.machine.RecipeIds.is(recipe.id, HyperCluster.MOD_ID, "wash_watermark");
    }

    @Override
    protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
        if (io == IO.OUT && isScrubRecipe(recipe) && rollsPoison()) {
            ActionResult poisoned = super.handleRecipeIO(withPoisonedDataset(recipe), io);
            if (poisoned.isSuccess()) {
                return poisoned;
            }
            // The flagged dataset stacks with nothing clean and did not fit: settle the batch clean.
        }
        if (isWashRecipe(recipe)) {
            // 0.6.8 · the distilled output inherits the watermarked input's training domain. GT
            // recipes cannot express "copy the NBT over", so the tower captures the domain when
            // the input settles (the watermarked stack is gone by export time) and stamps the
            // twin on the way out. The slot rides the tower's persisted state: a save mid-wash
            // keeps the stamp.
            if (io == IO.IN &&
                    machine instanceof dev.hypercluster.common.machine.DataScrubbingTowerMachine intake) {
                ItemStack template = dev.hypercluster.common.machine.MultiblockItemBuses.take(intake,
                        SyntheticDatasetItem::isWatermarked, 1, true);
                intake.setPendingWashDomain(template.isEmpty() ? null : SyntheticDatasetItem.domain(template));
            }
            if (io == IO.OUT &&
                    machine instanceof dev.hypercluster.common.machine.DataScrubbingTowerMachine tower) {
                TelemetryDomain domain = TelemetryDomain.byId(tower.getPendingWashDomain());
                if (domain != null) {
                    return super.handleRecipeIO(withStampedDistillate(recipe, domain), io);
                }
            }
        }
        return super.handleRecipeIO(recipe, io);
    }

    /** A copy of {@code recipe} whose distilled output is stamped with {@code domain}. */
    public static GTRecipe withStampedDistillate(GTRecipe recipe, TelemetryDomain domain) {
        GTRecipe stamped = recipe.copy();
        stamped.outputs.replaceAll((capability, contents) -> capability != ItemRecipeCapability.CAP ?
                contents :
                contents.stream().map(content -> stampedDistillate(content, domain)).toList());
        return stamped;
    }

    private static Content stampedDistillate(Content content, TelemetryDomain domain) {
        ItemStack stack = outputStack(content);
        if (stack.isEmpty() || !SyntheticDatasetItem.isDistilled(stack)) {
            return content;
        }
        // Same contract as the poison swap: GT's item capability casts contents back to
        // Ingredient at settlement, so the stamped stack rides in a SizedIngredient.
        return new Content(SizedIngredient.create(SyntheticDatasetItem.distilled(domain)), content.chance,
                content.maxChance, content.tierChanceBoost);
    }

    /** The roll of one batch: server-side, from the level's random. */
    protected boolean rollsPoison() {
        int oneIn = poisonOneIn;
        if (oneIn <= 1) {
            return oneIn == 1;
        }
        return machine.self().getLevel().getRandom().nextInt(oneIn) == 0;
    }

    /** A copy of {@code recipe} whose dataset output is flagged as poisoned; anything else is shared. */
    public static GTRecipe withPoisonedDataset(GTRecipe recipe) {
        GTRecipe poisoned = recipe.copy();
        poisoned.outputs.replaceAll((capability, contents) -> capability != ItemRecipeCapability.CAP ?
                contents :
                contents.stream().map(ScrubbingRecipeLogic::poisonDataset).toList());
        return poisoned;
    }

    private static Content poisonDataset(Content content) {
        ItemStack stack = outputStack(content);
        if (stack.isEmpty() || !TelemetryDomain.isDataset(stack)) {
            return content;
        }
        // GT's item capability is typed on Ingredient and its settlement casts the content to one
        // (ItemRecipeCapability.copyInner), so a raw ItemStack here would crash the tower's tick.
        return new Content(SizedIngredient.create(HighPurityDatasetItem.poisoned(stack)), content.chance,
                content.maxChance, content.tierChanceBoost);
    }

    /**
     * The representative stack of an item content. A recipe that went through GT's JSON
     * round-trip stores its item contents as {@link Ingredient}s
     * ({@code ItemRecipeCapability extends RecipeCapability<Ingredient>}), never as bare stacks;
     * an in-memory recipe may still hold an {@link ItemStack}. Both shapes are read here.
     */
    public static ItemStack outputStack(Content content) {
        if (content.content instanceof ItemStack stack) {
            return stack;
        }
        Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
        if (ingredient == null) {
            return ItemStack.EMPTY;
        }
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0];
    }
}
