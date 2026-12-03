package dev.hypercluster.common.machine.datacenter;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.CWURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.machine.TelemetrySettlement;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

/** Keeps the vanilla modifier's overclocks and parallels, then applies the hatch's inference plan. */
public final class IndustrialInference {

    private static final String PLAN_KEY = "hypercluster_industrial_inference";

    /** Chance code that forces probability by-products to 100% (a charged DeepThink router). */
    public static final int FORCE_CHANCE = 511;

    /** By-product chance (percent) a rented closed-source model adds: base / good / best. */
    public static final int CLOUD_CHANCE_BASE = 125;
    public static final int CLOUD_CHANCE_GOOD = 150;
    public static final int CLOUD_CHANCE_BEST = 200;

    /** A backdoored LoRA leaks one corrupted noise per this many boosted batches (少量噪点). */
    public static final int BACKDOOR_NOISE_ONE_IN = 20;

    /**
     * The EU/t discount a backdoored LoRA keeps: the rest of its 25% saving leaks away as extra
     * power draw (额外耗电). The router's own DeepThink contribution is never reduced.
     */
    public static final int BACKDOOR_DISCOUNT = 10;

    /** 0.6.8 — by-product chance (percentage points) the balanced domain-mix bonus adds. */
    public static final int BALANCED_CHANCE_BONUS = 25;

    /** 0.6.8 — by-product chance (percentage points) one overfit level cuts off the plan. */
    public static final int OVERFIT_CHANCE_PENALTY = 25;

    /** 0.6.8 — by-product chance (percentage points) a provider watermark cuts off the plan. */
    public static final int WATERMARK_CHANCE_PENALTY = 50;

    private IndustrialInference() {}

    /**
     * One settled inference plan. {@code chancePercent} is the by-product chance multiplier in
     * percent ({@code 200} = ×2, 0 = leave alone, {@value #FORCE_CHANCE} = force 100%);
     * {@code noise} adds the backdoor's scrap-noise by-product.
     */
    public record Plan(int demand, int discount, int chancePercent, boolean noise) {

        /** Packs the plan into the 32-bit recipe-data marker (15 / 7 / 1 / 9 bits). */
        int encoded() {
            int chance = chancePercent >= FORCE_CHANCE ? FORCE_CHANCE : Math.min(FORCE_CHANCE - 1, chancePercent);
            return (demand & 0x7FFF) << 17 | (discount & 0x7F) << 10 | (noise ? 1 : 0) << 9 | chance;
        }

        /** True when the marker's by-product chance must be forced to 100%. */
        static boolean forcesChance(int marker) {
            return (marker & FORCE_CHANCE) == FORCE_CHANCE;
        }

        /** The marker's by-product chance multiplier in percent (0 = leave chances alone). */
        static int chancePercent(int marker) {
            return forcesChance(marker) ? 0 : marker & FORCE_CHANCE;
        }

        static int demand(int marker) {
            return marker >>> 17;
        }

        static int discount(int marker) {
            return marker >>> 10 & 0x7F;
        }

        static boolean noise(int marker) {
            return (marker & 1 << 9) != 0;
        }
    }

    public static void installRecipeModifiers() {
        for (var entry : GTRegistries.MACHINES.entries()) {
            if (!entry.getKey().getNamespace().equals("gtceu") ||
                    !(entry.getValue() instanceof MultiblockMachineDefinition definition)) {
                continue;
            }
            var base = definition.getRecipeModifier();
            definition.setRecipeModifier((machine, recipe) -> {
                var original = base.getModifier(machine, recipe);
                int plan = recipe.data.getInt(PLAN_KEY);
                return plan == 0 ? original : original.andThen(resolved -> applyPlan(resolved, plan));
            });
        }
    }

    /** True when the recipe carries an industrial inference plan (0.6.7: also hybrid-cloud plans). */
    public static boolean hasPlan(GTRecipe recipe) {
        return recipe.data.contains(PLAN_KEY);
    }

    static GTRecipe mark(GTRecipe recipe, Plan plan) {
        GTRecipe tagged = recipe.copy();
        // GTRecipe.copy shares the data tag unless it is explicitly copied.
        tagged.data = recipe.data.copy();
        tagged.data.putInt(PLAN_KEY, plan.encoded());
        return tagged;
    }

    static boolean matchesPlan(GTRecipe recipe, Plan current) {
        return current != null && recipe.data.getInt(PLAN_KEY) == current.encoded();
    }

    /**
     * The plan a hatch's card earns for {@code recipe}: the domain decides which chip or LoRA
     * counts, a LoRA's rank / merge / backdoor scale the by-product chance, and an online charged
     * DeepSeek Pro router forces probability by-products to 100%. {@code null} when nothing applies.
     *
     * <p>
     * 0.6.7 · {@code cloudModel} is the closed-source model a hybrid-cloud uplink is dialling, or
     * null when the hatch is running on the room's own silicon. A cloud model <b>does not need a
     * card</b>: it contributes the base discount and its own by-product quality, which is the whole
     * point of renting one — a room with no spare VRAM still gets 降耗电 / 概率副产提升 / 免维护.
     */
    static Plan plan(WorkableElectricMultiblockMachine host, GTRecipe recipe, ItemStack card,
                     List<MoeRouterRackMachine> routers, @Nullable AIModelDefinition cloudModel) {
        TelemetryDomain domain = TelemetryDomain.byId(TelemetrySettlement.domainOf(recipe.getType()));
        if (domain == null) {
            return null;
        }
        boolean lora = card.getItem() instanceof LoraCardItem && LoraCardItem.covers(card, domain.id());
        boolean aligned = card.is(domain.alignedChip());
        boolean ordinary = card.is(domain.edgeChip());
        if (!ordinary && !aligned && !lora && routers.isEmpty() && cloudModel == null) {
            return null;
        }
        boolean deepThink = routers.stream().anyMatch(router -> router.isDeepThink() &&
                router.loadedModel() == AIModels.DEEPSEEK_V6767_PRO);
        boolean backdoor = lora && LoraCardItem.hasBackdoor(card);
        int scale = 1 << Math.max(0, host.getTier() - GTValues.IV);
        int discount = aligned ? 50 : backdoor && !deepThink ? BACKDOOR_DISCOUNT : 25;
        int chance = lora ? LoraCardItem.chancePercent(card) : 0;
        if (cloudModel != null) {
            // Rented inference keeps at least the ordinary 25% saving: a backdoored LoRA's leaked
            // power draw is repaired by the model, and the model adds its own by-product quality.
            discount = Math.max(discount, 25);
            chance = Math.max(chance, cloudChance(cloudModel));
        }
        // 0.6.8 · the deployed weights' persisted quality flags raise (or sink) the bonus
        // ceiling: GRPO self-play levels lift both the by-product chance and the EU/t discount,
        // the balanced domain mix adds chance on top, an overfit streak or a provider watermark
        // cuts the chance back down. Only resident routers contribute.
        int grpo = 0;
        int overfit = 0;
        boolean balanced = false;
        boolean watermark = false;
        for (MoeRouterRackMachine router : routers) {
            if (!router.isInferenceOnline()) {
                continue;
            }
            grpo = Math.max(grpo, router.deployedGrpoLevel());
            overfit = Math.max(overfit, router.deployedOverfitLevel());
            balanced |= router.deployedBalanced();
            watermark |= router.deployedWatermarked();
        }
        if (grpo > 0) {
            chance += dev.hypercluster.common.machine.training.GrpoPlan.chanceBonus(grpo);
            discount = Math.min(dev.hypercluster.common.machine.training.GrpoPlan.MAX_DISCOUNT,
                    discount + dev.hypercluster.common.machine.training.GrpoPlan.discountBonus(grpo));
        }
        if (balanced) {
            chance += BALANCED_CHANCE_BONUS;
        }
        int penalty = overfit * OVERFIT_CHANCE_PENALTY + (watermark ? WATERMARK_CHANCE_PENALTY : 0);
        if (penalty > 0) {
            chance -= penalty;
        }
        if (chance > 0) {
            chance = Math.min(chance, FORCE_CHANCE - 1);
        } else {
            chance = 0;
        }
        if (deepThink) {
            chance = FORCE_CHANCE;
        }
        return new Plan((aligned ? 8 : 2) * scale, discount, chance, backdoor);
    }

    /** By-product chance a rented closed-source model contributes, in percent. */
    public static int cloudChance(@Nullable AIModelDefinition model) {
        if (model == null) {
            return 0;
        }
        if (model.has(AIModelDefinition.Trait.MAX_REAGENT_SAVING)) {
            return CLOUD_CHANCE_BEST;
        }
        if (model.has(AIModelDefinition.Trait.CHEM_NOISE_SUPPRESSION)) {
            return CLOUD_CHANCE_GOOD;
        }
        return CLOUD_CHANCE_BASE;
    }

    private static GTRecipe applyPlan(GTRecipe recipe, int plan) {
        if (recipe.getTickInputContents(EURecipeCapability.CAP).isEmpty() ||
                !recipe.getTickInputContents(CWURecipeCapability.CAP).isEmpty()) {
            return recipe;
        }
        GTRecipe upgraded = recipe.copy();
        int max = ChanceLogic.getMaxChancedValue();
        upgraded.tickInputs.put(CWURecipeCapability.CAP, List.of(new Content(Plan.demand(plan), max, max, 0)));
        upgraded.tickInputs.computeIfPresent(EURecipeCapability.CAP,
                (capability, contents) -> contents.stream().map(content -> {
                    EnergyStack energy = EURecipeCapability.CAP.of(content.content);
                    long voltage = Math.max(1, Math.round(energy.voltage() * (100 - Plan.discount(plan)) / 100.0));
                    return new Content(new EnergyStack(voltage, energy.amperage()), content.chance, content.maxChance,
                            content.tierChanceBoost);
                }).toList());
        int chancePercent = Plan.chancePercent(plan);
        boolean force = Plan.forcesChance(plan);
        if (chancePercent > 0 || force) {
            // Preserve quantities and GT's chance logic. AND/XOR groups must still roll as groups.
            upgraded.outputs.replaceAll((capability, contents) -> contents.stream()
                    .map(content -> raiseChance(content, chancePercent, force)).toList());
            upgraded.tickOutputs.replaceAll((capability, contents) -> contents.stream()
                    .map(content -> raiseChance(content, chancePercent, force)).toList());
        }
        if (Plan.noise(plan)) {
            // The backdoor's scrap: one corrupted noise per BACKDOOR_NOISE_ONE_IN boosted batches.
            List<Content> items = new ArrayList<>(upgraded.outputs.getOrDefault(ItemRecipeCapability.CAP, List.of()));
            // Item contents must be Ingredients (see ScrubbingRecipeLogic): GT casts them on settle.
            items.add(new Content(SizedIngredient.create(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get())), 1,
                    BACKDOOR_NOISE_ONE_IN, 0));
            upgraded.outputs.put(ItemRecipeCapability.CAP, items);
        }
        return upgraded;
    }

    private static Content raiseChance(Content content, int chancePercent, boolean force) {
        if (content.chance <= 0 || content.chance >= content.maxChance) {
            return content;
        }
        // Keep boosted entries in the chanced group even at the top of the probability range.
        int chance = force ? content.maxChance :
                (int) Math.min(content.maxChance - 1L, (long) content.chance * chancePercent / 100L);
        return new Content(content.content, chance, content.maxChance, content.tierChanceBoost);
    }
}
