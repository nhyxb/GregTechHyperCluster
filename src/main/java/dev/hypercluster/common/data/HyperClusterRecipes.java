package dev.hypercluster.common.data;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.MarkerMaterials;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.GTCraftingComponents;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine;
import dev.hypercluster.common.machine.datacenter.KvCacheRating;

import static com.gregtechceu.gtceu.api.GTValues.EV;
import static com.gregtechceu.gtceu.api.GTValues.HV;
import static com.gregtechceu.gtceu.api.GTValues.IV;
import static com.gregtechceu.gtceu.api.GTValues.LuV;

/**
 * GregTech HyperCluster recipes, injected through {@code IGTAddon#addRecipes}. All recipe ids live
 * in the {@code hypercluster} namespace and are part of the telemetry whitelist.
 */
public final class HyperClusterRecipes {

    private HyperClusterRecipes() {}

    public static void init(java.util.function.Consumer<FinishedRecipe> provider) {
        registerMicroBurnerRecipes(provider);
        registerTelemetryOreWashingRecipes(provider);
        registerTelemetryChemicalRecipes(provider);
        // 0.6.6 — the metallurgy and assembly chains.
        registerIndustryTelemetryRecipes(provider);
        registerDataScrubbingRecipes(provider);
        registerFineTuningRecipes(provider);
        registerSurvivalRecipes(provider);
        registerInferenceScrubbingRecipes(provider);
        registerDatacenterSurvivalRecipes(provider);
        registerCloudSurvivalRecipes(provider);
        registerLuVRecipes(provider);
        registerTopologyRecipes(provider);
        registerContextCompressionRecipes(provider);
        registerRedTeamExpansionRecipes(provider);
        registerIndustrySurvivalRecipes(provider);
        GTRecipeTypes.VACUUM_RECIPES
                .recipeBuilder(HyperCluster.id("recycle_hot_pcb_coolant"))
                .inputFluids(HyperClusterFluids.HOT_PCB_COOLANT.getFluid(1000))
                .outputFluids(GTMaterials.PCBCoolant.getFluid(1000))
                .EUt(120).duration(100).save(provider);
        VanillaRecipeHelper.addShapedRecipe(provider, true, HyperCluster.id("hv_telemetry_hatch"),
                HyperClusterMachines.HV_TELEMETRY_HATCH.asStack(1),
                "LCL", " B ",
                'L', HyperClusterItems.BLANK_CARRIER.get(),
                'C', GTCraftingComponents.CIRCUIT.get(HV),
                'B', com.gregtechceu.gtceu.common.data.GTMachines.ITEM_EXPORT_BUS[HV].asStack(1));
    }

    /** The two domains 0.6.6 adds to the telemetry chain. */
    private static final TelemetryDomain[] INDUSTRY_DOMAINS = { TelemetryDomain.METALLURGY,
            TelemetryDomain.ASSEMBLY };

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.1 chain — micro burner + telemetry ore washing //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void registerMicroBurnerRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // P03 — burn a telemetry log and a blank carrier into a mining edge chip.
        HyperClusterRecipeTypes.MICRO_BURNER_RECIPES
                .recipeBuilder(HyperCluster.id("burn_mining_edge_chip"))
                .inputItems(new ItemStack(HyperClusterItems.MINING_TELEMETRY_LOG.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(new ItemStack(HyperClusterItems.MINING_EDGE_CHIP.get()))
                .save(provider);

        // 0.2 — burn a high-purity mining dataset + carrier into a mining chip: the purified
        // dataset is a verified sample, so burning it costs 1/4 the energy and runs 2x faster
        // than the raw-log recipe (128 EU/t × 64t vs 512 × 128).
        HyperClusterRecipeTypes.MICRO_BURNER_RECIPES
                .recipeBuilder(HyperCluster.id("burn_mining_edge_chip_pure"))
                .inputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_MINING_DATASET.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(new ItemStack(HyperClusterItems.MINING_EDGE_CHIP.get()))
                .EUt(128)
                .duration(64)
                .save(provider);

        // 0.2 — burn a high-purity chemical dataset + carrier into a chemical edge chip.
        HyperClusterRecipeTypes.MICRO_BURNER_RECIPES
                .recipeBuilder(HyperCluster.id("burn_chemical_edge_chip"))
                .inputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_CHEMICAL_DATASET.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(new ItemStack(HyperClusterItems.CHEMICAL_EDGE_CHIP.get()))
                .save(provider);

        // 0.6.6 — the metallurgy and assembly datasets burn into their domain chips the same way.
        for (TelemetryDomain domain : INDUSTRY_DOMAINS) {
            HyperClusterRecipeTypes.MICRO_BURNER_RECIPES
                    .recipeBuilder(HyperCluster.id("burn_" + domain.id() + "_edge_chip"))
                    .inputItems(new ItemStack(domain.dataset()))
                    .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                    .outputItems(new ItemStack(domain.edgeChip()))
                    .save(provider);
        }

        // 0.6.5 — clone one open-weight module onto a fresh blank carrier: the template module
        // is notConsumable (kept in its slot), the carrier is consumed, and the clone inherits
        // the template's whole identity (model id, domain, precision, version, runs) through
        // WeightCloneRecipeLogic at settlement time.
        HyperClusterRecipeTypes.MICRO_BURNER_RECIPES
                .recipeBuilder(HyperCluster.id("clone_open_weight_module"))
                .notConsumable(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()))
                .duration(256)
                .save(provider);
    }

    private static void registerTelemetryOreWashingRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Mirrored base wash recipe: identical inputs/outputs to GTCEu's own
        // wash_copper_crushed_ore_to_purified_ore (circuit #1, 1000 mB water).
        HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES
                .recipeBuilder(HyperCluster.id("wash_copper_crushed_ore_to_purified_ore"))
                .inputItems(ChemicalHelper.get(TagPrefix.crushed, GTMaterials.Copper))
                .circuitMeta(1)
                .inputFluids(GTMaterials.Water.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.crushedPurified, GTMaterials.Copper))
                .chancedOutput(TagPrefix.dust, GTMaterials.Cobalt, "1/3", 0)
                .outputItems(TagPrefix.dust, GTMaterials.Stone)
                .save(provider);

        // P03 — chip-enhanced wash: 90% less water, same products, chip stays retrievable.
        // Strict isolation from the base recipe by programmed circuit #2.
        HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES
                .recipeBuilder(HyperCluster.id("wash_copper_crushed_ore_to_purified_ore_chip"))
                .inputItems(ChemicalHelper.get(TagPrefix.crushed, GTMaterials.Copper))
                .notConsumable(new ItemStack(HyperClusterItems.MINING_EDGE_CHIP.get()))
                .circuitMeta(2)
                .inputFluids(GTMaterials.Water.getFluid(100))
                .outputItems(ChemicalHelper.get(TagPrefix.crushedPurified, GTMaterials.Copper))
                .chancedOutput(TagPrefix.dust, GTMaterials.Cobalt, "1/3", 0)
                .outputItems(TagPrefix.dust, GTMaterials.Stone)
                .save(provider);

        // 0.2.1 — LoRA-specialised wash (circuit #3 + a non-consumed mining LoRA card): the rare
        // cobalt by-product chance rises from 1/3 to 2/3. Strict isolation by circuit number.
        HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES
                .recipeBuilder(HyperCluster.id("wash_copper_crushed_ore_to_purified_ore_lora"))
                .inputItems(ChemicalHelper.get(TagPrefix.crushed, GTMaterials.Copper))
                .notConsumable(new ItemStack(HyperClusterItems.MINING_LORA_CARD.get()))
                .circuitMeta(3)
                .inputFluids(GTMaterials.Water.getFluid(100))
                .outputItems(ChemicalHelper.get(TagPrefix.crushedPurified, GTMaterials.Copper))
                .chancedOutput(TagPrefix.dust, GTMaterials.Cobalt, "2/3", 0)
                .outputItems(TagPrefix.dust, GTMaterials.Stone)
                .save(provider);

        // 0.2.1 — aligned-chip wash (circuit #4 + a non-consumed aligned mining edge chip):
        // the red-team validated chip runs the same wash at 25% less energy (16 -> 12 EU/t),
        // no adversarial noise interference.
        HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES
                .recipeBuilder(HyperCluster.id("wash_copper_crushed_ore_to_purified_ore_aligned"))
                .inputItems(ChemicalHelper.get(TagPrefix.crushed, GTMaterials.Copper))
                .notConsumable(new ItemStack(HyperClusterItems.ALIGNED_MINING_EDGE_CHIP.get()))
                .circuitMeta(4)
                .inputFluids(GTMaterials.Water.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.crushedPurified, GTMaterials.Copper))
                .chancedOutput(TagPrefix.dust, GTMaterials.Cobalt, "1/3", 0)
                .outputItems(TagPrefix.dust, GTMaterials.Stone)
                .EUt(12)
                .duration(400)
                .save(provider);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.2 chain — EV telemetry chemical processing //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void registerTelemetryChemicalRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Mirrored base EV chemical recipe: identical inputs/outputs to GTCEu 7.4.0's own
        // chemical_reactor/indium_concentrate_separation (600 EU/t × 50t, circuit #1):
        // 4 aluminium dust + 1000mB indium concentrate -> 1 small indium dust
        // + 4 aluminium sulfite dust + 1000mB lead zinc solution.
        HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES
                .recipeBuilder(HyperCluster.id("indium_concentrate_separation"))
                .inputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Aluminium, 4))
                .circuitMeta(1)
                .inputFluids(GTMaterials.IndiumConcentrate.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.Indium))
                .outputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.AluminiumSulfite, 4))
                .outputFluids(GTMaterials.LeadZincSolution.getFluid(1000))
                .EUt(600)
                .duration(50)
                .save(provider);

        // 0.2 — chip-enhanced separation: HALF the auxiliary aluminium dust (4 -> 2) with the
        // aluminium sulfite output reduced to 2 as well (aluminium conservation 2 -> 2), identical
        // indium/solution yields, chemical edge chip stays retrievable. Strict isolation by circuit #2.
        HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES
                .recipeBuilder(HyperCluster.id("indium_concentrate_separation_chip"))
                .inputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Aluminium, 2))
                .notConsumable(new ItemStack(HyperClusterItems.CHEMICAL_EDGE_CHIP.get()))
                .circuitMeta(2)
                .inputFluids(GTMaterials.IndiumConcentrate.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.Indium))
                .outputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.AluminiumSulfite, 2))
                .outputFluids(GTMaterials.LeadZincSolution.getFluid(1000))
                .EUt(600)
                .duration(50)
                .save(provider);

        // 0.2.1 — LoRA-specialised separation (circuit #3 + a non-consumed chemical LoRA card):
        // DOUBLE the small indium yield from the same 2 aluminium dust (better reagent economy AND
        // yield), aluminium conservation kept at 2 -> 2 sulfite. Strict isolation by circuit #3.
        HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES
                .recipeBuilder(HyperCluster.id("indium_concentrate_separation_lora"))
                .inputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Aluminium, 2))
                .notConsumable(new ItemStack(HyperClusterItems.CHEMICAL_LORA_CARD.get()))
                .circuitMeta(3)
                .inputFluids(GTMaterials.IndiumConcentrate.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.Indium, 2))
                .outputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.AluminiumSulfite, 2))
                .outputFluids(GTMaterials.LeadZincSolution.getFluid(1000))
                .EUt(600)
                .duration(50)
                .save(provider);

        // 0.2.1 — aligned-chip separation (circuit #4 + a non-consumed aligned chemical edge chip):
        // the red-team validated chip runs the base recipe at 25% less energy (600 -> 450 EU/t),
        // no adversarial noise interference.
        HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES
                .recipeBuilder(HyperCluster.id("indium_concentrate_separation_aligned"))
                .inputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Aluminium, 4))
                .notConsumable(new ItemStack(HyperClusterItems.ALIGNED_CHEMICAL_EDGE_CHIP.get()))
                .circuitMeta(4)
                .inputFluids(GTMaterials.IndiumConcentrate.getFluid(1000))
                .outputItems(ChemicalHelper.get(TagPrefix.dustSmall, GTMaterials.Indium))
                .outputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.AluminiumSulfite, 4))
                .outputFluids(GTMaterials.LeadZincSolution.getFluid(1000))
                .EUt(450)
                .duration(50)
                .save(provider);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.2 chain — EV data scrubbing tower //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void registerDataScrubbingRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // (0.3) the two base scrub recipes moved to registerInferenceScrubbingRecipes: they now
        // carry the hc_inference_boost whitelist tag for the IV inference hatch.

        // Every output is processable: formatted corrupted noise recovers raw silicon powder.
        HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES
                .recipeBuilder(HyperCluster.id("recycle_corrupted_noise"))
                .inputItems(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get(), 4))
                .inputFluids(GTMaterials.DistilledWater.getFluid(250))
                .outputItems(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon))
                .EUt(1024)
                .duration(100)
                .save(provider);

        // 0.6.8 — the watermark wash: watermarked synthetic data in, the scrubbed variant of the
        // same training domain out (the tower's recipe logic copies the domain tag at settle).
        // Some of the provider's tracking junk falls out as corrupted noise.
        HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES
                .recipeBuilder(HyperCluster.id("wash_watermark"))
                .inputItems(new ItemStack(HyperClusterItems.WATERMARKED_SYNTHETIC_DATASET.get()))
                .inputFluids(GTMaterials.DistilledWater.getFluid(500))
                .outputItems(new ItemStack(HyperClusterItems.DISTILLED_SYNTHETIC_DATASET.get()))
                .chancedOutput(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get()), "3/10", 0)
                .EUt(GTValues.V[GTValues.EV])
                .duration(200)
                .save(provider);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.2.1 — EV LoRA engraving chamber + red-team sandbox //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void registerFineTuningRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Engrave the mining LoRA card: high-purity mining dataset + blank carrier + golden
        // labelled sample + distilled water. EV power from the multiblock's energy hatch.
        HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_mining_lora_card"))
                .inputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_MINING_DATASET.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .inputItems(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()))
                .inputFluids(GTMaterials.DistilledWater.getFluid(500))
                .outputItems(new ItemStack(HyperClusterItems.MINING_LORA_CARD.get()))
                .save(provider);

        // Engrave the chemical LoRA card: same contract in the chemical domain.
        HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_chemical_lora_card"))
                .inputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_CHEMICAL_DATASET.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .inputItems(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()))
                .inputFluids(GTMaterials.DistilledWater.getFluid(500))
                .outputItems(new ItemStack(HyperClusterItems.CHEMICAL_LORA_CARD.get()))
                .save(provider);

        // 0.6.6 — the metallurgy and assembly LoRA cards: same contract in their domains. The
        // chamber's family / rank settings and the dataset's poison flag are written onto the
        // card at settlement (LoraEngravingRecipeLogic), so the recipe itself stays this plain.
        for (TelemetryDomain domain : INDUSTRY_DOMAINS) {
            HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES
                    .recipeBuilder(HyperCluster.id("engrave_" + domain.id() + "_lora_card"))
                    .inputItems(new ItemStack(domain.dataset()))
                    .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                    .inputItems(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()))
                    .inputFluids(GTMaterials.DistilledWater.getFluid(500))
                    .outputItems(new ItemStack(domain.loraCard()))
                    .save(provider);
        }

        // 0.6.6 — merge two same-family, same-rank LoRA cards of different domains into one
        // merged card. The pair is validated and fused by the chamber before the inputs are
        // consumed; a bus without a qualifying pair never starts this recipe.
        HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES
                .recipeBuilder(HyperCluster.id("merge_lora_cards"))
                .inputItems(TelemetryDomain.LORA_CARDS, 2)
                .outputItems(new ItemStack(HyperClusterItems.MERGED_LORA_CARD.get()))
                .duration(400)
                .save(provider);

        // 0.6.5 — quantise a module one step down the one-way FP16 -> INT8 -> INT4 ladder.
        // The source module is notConsumable (it stays in its slot), the carrier is consumed,
        // and the output is stamped with the source identity plus the next quant level in
        // QuantizeRecipeLogic. Circuit #7 = INT8 (from fp16), circuit #8 = INT4 (from int8).
        for (var step : new String[][] { { OpenWeightModuleItem.QUANT_INT8,
                OpenWeightModuleItem.QUANT_FP16 },
                { OpenWeightModuleItem.QUANT_INT4,
                        OpenWeightModuleItem.QUANT_INT8 } }) {
            HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES
                    .recipeBuilder(HyperCluster.id("quantize_" + step[1]))
                    .notConsumable(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()))
                    .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                    .circuitMeta(step[0].equals(OpenWeightModuleItem.QUANT_INT8) ?
                            QuantizePlan.CIRCUIT_INT8 : QuantizePlan.CIRCUIT_INT4)
                    .addData(QuantizePlan.QUANT_DATA, step[0])
                    .addData(QuantizePlan.QUANT_FROM_DATA, step[1])
                    .outputItems(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()))
                    .EUt(2048)
                    .duration(200)
                    .save(provider);
        }

        // Red-team the mining edge chip: corrupted noise serves as adversarial samples; a chip
        // that survives comes out aligned (circuit #4 recipes at 25% less energy).
        HyperClusterRecipeTypes.RED_TEAM_TESTING_RECIPES
                .recipeBuilder(HyperCluster.id("align_mining_edge_chip"))
                .inputItems(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get(), 2))
                .inputItems(new ItemStack(HyperClusterItems.MINING_EDGE_CHIP.get()))
                .outputItems(new ItemStack(HyperClusterItems.ALIGNED_MINING_EDGE_CHIP.get()))
                .save(provider);

        // Red-team the chemical edge chip: same contract in the chemical domain.
        HyperClusterRecipeTypes.RED_TEAM_TESTING_RECIPES
                .recipeBuilder(HyperCluster.id("align_chemical_edge_chip"))
                .inputItems(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get(), 2))
                .inputItems(new ItemStack(HyperClusterItems.CHEMICAL_EDGE_CHIP.get()))
                .outputItems(new ItemStack(HyperClusterItems.ALIGNED_CHEMICAL_EDGE_CHIP.get()))
                .save(provider);

        // 0.6.6 — the metallurgy and assembly chips align the same way.
        for (TelemetryDomain domain : INDUSTRY_DOMAINS) {
            HyperClusterRecipeTypes.RED_TEAM_TESTING_RECIPES
                    .recipeBuilder(HyperCluster.id("align_" + domain.id() + "_edge_chip"))
                    .inputItems(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get(), 2))
                    .inputItems(new ItemStack(domain.edgeChip()))
                    .outputItems(new ItemStack(domain.alignedChip()))
                    .save(provider);
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.2 — survival (workbench) recipes: the whole chain stays craftable without /give //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void registerSurvivalRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Blank carrier: a silicon wafer in a polyethylene shell, formatted by one HV circuit.
        // Yields 2 carriers per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("blank_carrier"),
                new ItemStack(HyperClusterItems.BLANK_CARRIER.get(), 2),
                "PWP",
                "PCP",
                'W', gtItem("silicon_wafer"),
                'C', GTCraftingComponents.CIRCUIT.get(HV),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene));

        // 0.2 — clean datasets format blank carriers: the scrubbing residue has a purpose.
        // 0.2.1 fix: yields 4 per craft so the clean-dataset route clearly beats the base recipe.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("blank_carrier_from_clean_dataset"),
                new ItemStack(HyperClusterItems.BLANK_CARRIER.get(), 4),
                "PDP",
                "WCW",
                'D', new ItemStack(HyperClusterItems.CLEAN_DATASET.get()),
                'W', gtItem("silicon_wafer"),
                'C', GTCraftingComponents.CIRCUIT.get(HV),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene));

        // HV micro burner: the GT laser-engraver pattern at HV (emitter + circuit + cables around
        // an HV machine hull, glass for the burn chamber).
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("hv_micro_burner"),
                HyperClusterMachines.HV_MICRO_BURNER.asStack(1),
                "ECE",
                "GMG",
                "WCW",
                'E', GTCraftingComponents.EMITTER.get(HV),
                'C', GTCraftingComponents.CIRCUIT.get(HV),
                'M', GTCraftingComponents.HULL.get(HV),
                'G', Items.GLASS,
                'W', GTCraftingComponents.CABLE.get(HV));

        // HV telemetry ore washer: an ordinary HV ore washer upgraded in place with an HV sensor,
        // a second HV circuit and HV cabling.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("hv_telemetry_ore_washer"),
                HyperClusterMachines.HV_TELEMETRY_ORE_WASHER.asStack(1),
                " S ",
                "CMC",
                "GWG",
                'S', GTCraftingComponents.SENSOR.get(HV),
                'C', GTCraftingComponents.CIRCUIT.get(HV),
                'M', GTMachines.ORE_WASHER[HV].asStack(1),
                'G', Items.GLASS,
                'W', GTCraftingComponents.CABLE.get(HV));

        // 0.2 — EV telemetry chemical reactor: the plain GT EV chemical reactor upgraded in place
        // with an EV sensor, a second EV circuit and EV cabling.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("ev_telemetry_chemical_reactor"),
                HyperClusterMachines.EV_TELEMETRY_CHEMICAL_REACTOR.asStack(1),
                " S ",
                "CMC",
                "GWG",
                'S', GTCraftingComponents.SENSOR.get(EV),
                'C', GTCraftingComponents.CIRCUIT.get(EV),
                'M', GTMachines.CHEMICAL_REACTOR[EV].asStack(1),
                'G', Items.GLASS,
                'W', GTCraftingComponents.CABLE.get(EV));

        // 0.2 — data scrubbing tower controller: an EV machine hull with a glass observation
        // stack, two EV circuits and titanium plating.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("data_scrubbing_tower"),
                HyperClusterMachines.DATA_SCRUBBING_TOWER.asStack(1),
                "GCG",
                "CMC",
                "GPG",
                'G', Items.GLASS,
                'C', GTCraftingComponents.CIRCUIT.get(EV),
                'M', GTCraftingComponents.HULL.get(EV),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Titanium));

        // 0.2.1 — LoRA engraving chamber: an EV hull wired behind glass with an EV sensor for
        // precise fine-tune optics and titanium plating.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("lora_engraving_chamber"),
                HyperClusterMachines.LORA_ENGRAVING_CHAMBER.asStack(1),
                "GSG",
                "CMC",
                "GPG",
                'G', Items.GLASS,
                'S', GTCraftingComponents.SENSOR.get(EV),
                'C', GTCraftingComponents.CIRCUIT.get(EV),
                'M', GTCraftingComponents.HULL.get(EV),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Titanium));

        // 0.2.1 — red-team sandbox: an EV hull behind glass with an EV emitter for adversarial
        // interference beams and titanium plating.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("red_team_sandbox"),
                HyperClusterMachines.RED_TEAM_SANDBOX.asStack(1),
                "GEG",
                "CMC",
                "GPG",
                'G', Items.GLASS,
                'E', GTCraftingComponents.EMITTER.get(EV),
                'C', GTCraftingComponents.CIRCUIT.get(EV),
                'M', GTCraftingComponents.HULL.get(EV),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Titanium));
    }

    /** Simple cross-mod item lookup for recipe ingredients (existence is asserted in GameTests). */
    private static ItemStack gtItem(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("gtceu", path)));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.3 — inference-assisted data scrubbing: recipes that really consume CWU/t //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.3 — inference-assisted data scrubbing: recipes that really consume CWU/t //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Both base scrubbing recipes are tagged {@code hc_inference_boost}: the IV inference hatch
     * attached to the tower boosts a tagged recipe when its chip can serve the demand (ordinary
     * edge chip: 2 CWU/t for a 25% EU/t cut; aligned chip: 8 CWU/t for 50%) and the optical link
     * delivers — the CWU/t is then billed every tick through the hatch's computation container,
     * so the discount exists exactly while computation is really consumed. Without CWU/t (or a
     * chip) the recipe runs under its original rules (2048 EU/t, nothing billed).
     */
    private static void registerInferenceScrubbingRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES
                .recipeBuilder(HyperCluster.id("scrub_mining_telemetry_log"))
                .inputItems(new ItemStack(HyperClusterItems.MINING_TELEMETRY_LOG.get()))
                .inputFluids(GTMaterials.DistilledWater.getFluid(1000))
                .outputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_MINING_DATASET.get()))
                .outputItems(new ItemStack(HyperClusterItems.CLEAN_DATASET.get()))
                .chancedOutput(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get()), "9/10", 0)
                .chancedOutput(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()), "1/10", 0)
                .addData(IvInferenceHatchMachine.INFERENCE_BOOST_TAG, 1)
                .save(provider);

        HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES
                .recipeBuilder(HyperCluster.id("scrub_chemical_telemetry_log"))
                .inputItems(new ItemStack(HyperClusterItems.CHEMICAL_TELEMETRY_LOG.get()))
                .inputFluids(GTMaterials.DistilledWater.getFluid(1000))
                .outputItems(new ItemStack(HyperClusterItems.HIGH_PURITY_CHEMICAL_DATASET.get()))
                .outputItems(new ItemStack(HyperClusterItems.CLEAN_DATASET.get()))
                .chancedOutput(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get()), "9/10", 0)
                .chancedOutput(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()), "1/10", 0)
                .addData(IvInferenceHatchMachine.INFERENCE_BOOST_TAG, 1)
                .save(provider);

        // 0.6.6 — the metallurgy and assembly logs scrub under the same rules (and the same
        // poisoned-sample roll of ScrubbingRecipeLogic).
        for (TelemetryDomain domain : INDUSTRY_DOMAINS) {
            HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES
                    .recipeBuilder(HyperCluster.id("scrub_" + domain.id() + "_telemetry_log"))
                    .inputItems(new ItemStack(domain.log()))
                    .inputFluids(GTMaterials.DistilledWater.getFluid(1000))
                    .outputItems(new ItemStack(domain.dataset()))
                    .outputItems(new ItemStack(HyperClusterItems.CLEAN_DATASET.get()))
                    .chancedOutput(new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get()), "9/10", 0)
                    .chancedOutput(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()), "1/10", 0)
                    .addData(IvInferenceHatchMachine.INFERENCE_BOOST_TAG, 1)
                    .save(provider);
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.3 — IV survival crafting: zero HPCA / research-station prerequisites //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Every 0.3 crafting recipe only uses materials a vanilla GTCEu 7.4.0 IV player can obtain
     * directly (steel, rubber, glass, copper, stainless steel, aluminium, silicon wafers, platinum
     * wiring, IV circuits/sensors/hulls, vanilla paper/sugar/dye). No HPCA component, no research
     * station / data bank / network switch product, no computation or data hatch is ever
     * required — asserted by {@code SurvivalCraftingTests}.
     */
    private static void registerDatacenterSurvivalRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Anti-static raised floor: a steel grating on rubber dampers, 8 tiles per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("raised_floor"),
                new ItemStack(HyperClusterBlocks.RAISED_FLOOR.get(), 8),
                "SSS",
                "RRR",
                "SSS",
                'S', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'R', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Rubber));

        // 42U intake casing: perforated steel/glass cold-aisle door around an IV circuit, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("rack_casing_intake"),
                new ItemStack(HyperClusterBlocks.RACK_CASING_INTAKE.get(), 4),
                "PGP",
                "PCP",
                "PGP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'G', Items.GLASS,
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // 42U exhaust casing: steel louvers over copper heat sinks around an IV circuit, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("rack_casing_exhaust"),
                new ItemStack(HyperClusterBlocks.RACK_CASING_EXHAUST.get(), 4),
                "PMP",
                "PCP",
                "PMP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'M', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Copper),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // IV compute blade: platinum-wired IV circuit on silicon wafers.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("iv_compute_blade"),
                new ItemStack(HyperClusterItems.IV_COMPUTE_BLADE.get()),
                "WSW",
                "SCS",
                "WSW",
                'W', ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Platinum),
                'S', gtItem("silicon_wafer"),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // Green snack pack (easter egg): green dye, sugar and paper.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("green_snack_pack"),
                new ItemStack(HyperClusterItems.GREEN_SNACK_PACK.get(), 2),
                " D ",
                "DSD",
                " P ",
                'D', Items.GREEN_DYE,
                'S', Items.SUGAR,
                'P', Items.PAPER);

        // Air-cooled compute rack controller: intake and exhaust casings around an IV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("air_cooled_compute_rack"),
                HyperClusterMachines.AIR_COOLED_COMPUTE_RACK.asStack(1),
                "ICI",
                "EME",
                "ICI",
                'I', HyperClusterBlocks.RACK_CASING_INTAKE.get(),
                'E', HyperClusterBlocks.RACK_CASING_EXHAUST.get(),
                'C', GTCraftingComponents.CIRCUIT.get(IV),
                'M', GTCraftingComponents.HULL.get(IV));

        // IV inference hatch: silicon wafers and fine silver wiring around an IV sensor.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("iv_inference_hatch"),
                HyperClusterMachines.IV_INFERENCE_HATCH.asStack(1),
                "WCW",
                "FSF",
                "WCW",
                'W', gtItem("silicon_wafer"),
                'C', GTCraftingComponents.CIRCUIT.get(IV),
                'F', ChemicalHelper.get(TagPrefix.wireFine, GTMaterials.Silver),
                'S', GTCraftingComponents.SENSOR.get(IV));

        // Precision CRAC: stainless steel airflow ducts over aluminium fins around an IV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("precision_crac"),
                HyperClusterMachines.PRECISION_CRAC.asStack(1),
                "PAP",
                "CMC",
                "PAP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.StainlessSteel),
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'C', GTCraftingComponents.CIRCUIT.get(IV),
                'M', GTCraftingComponents.HULL.get(IV));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.4 — IV closed-source cloud: satellite station survival crafting //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Every 0.4 crafting recipe only uses materials a vanilla GTCEu 7.4.0 IV player can obtain
     * directly (steel, aluminium, stainless steel, glass, polyethylene, IV circuits/sensors and
     * machine hulls) — the closed-source cloud stays zero-HPCA and zero-research-station, so an
     * IV player builds the ground station before any HPCA or research loop exists. No
     * computation hatch, no network switch, no data bank appears anywhere in the ingredient
     * graph — asserted by {@code SurvivalCraftingTests}.
     */
    private static void registerCloudSurvivalRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Galvanised dish frame: perforated steel around an IV circuit, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("satellite_dish_frame"),
                new ItemStack(HyperClusterBlocks.SATELLITE_DISH_FRAME.get(), 4),
                "PGP",
                "PCP",
                "PGP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'G', Items.GLASS,
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // Mesh reflector panel: aluminium sheet over fine silver wiring, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("satellite_dish_panel"),
                new ItemStack(HyperClusterBlocks.SATELLITE_DISH_PANEL.get(), 4),
                "AWA",
                "WCW",
                "AWA",
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'W', ChemicalHelper.get(TagPrefix.wireFine, GTMaterials.Silver),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // Feed horn: an IV sensor waveguide in an aluminium collar.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("satellite_feed_horn"),
                new ItemStack(HyperClusterBlocks.SATELLITE_FEED_HORN.get(), 1),
                " A ",
                "GSG",
                " A ",
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'G', Items.GLASS,
                'S', GTCraftingComponents.SENSOR.get(IV));

        // Token credit card: polyethylene shell around an IV circuit.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("token_credit_card"),
                new ItemStack(HyperClusterItems.TOKEN_CREDIT_CARD.get(), 1),
                "PPP",
                "PCP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // API credential card: polyethylene shell around an IV identity sensor.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("api_credential_card"),
                new ItemStack(HyperClusterItems.API_CREDENTIAL_CARD.get(), 1),
                "PPP",
                "PSP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene),
                'S', GTCraftingComponents.SENSOR.get(IV));

        // The station controller: frame, panels and one feed horn around an IV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("api_satellite_station"),
                HyperClusterMachines.API_SATELLITE_STATION.asStack(1),
                "PHP",
                "FMF",
                "FCF",
                'P', HyperClusterBlocks.SATELLITE_DISH_PANEL.get(),
                'H', HyperClusterBlocks.SATELLITE_FEED_HORN.get(),
                'F', HyperClusterBlocks.SATELLITE_DISH_FRAME.get(),
                'M', GTCraftingComponents.HULL.get(IV),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // Local fallback gateway: stainless ducts over aluminium fins around an IV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("local_fallback_gateway"),
                HyperClusterMachines.LOCAL_FALLBACK_GATEWAY.asStack(1),
                "PAP",
                "CMC",
                "PAP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.StainlessSteel),
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'C', GTCraftingComponents.CIRCUIT.get(IV),
                'M', GTCraftingComponents.HULL.get(IV));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6 — LuV smart compute: cold-plate cooling, UPS, training, offload //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Every 0.6 crafting recipe only uses materials a vanilla GTCEu 7.4.0 LuV player can obtain
     * directly (steel, stainless steel, tungsten-steel, polyethylene, glass, silicon wafers,
     * platinum wiring, LuV circuits/sensors/emitters/hulls, vanilla paper/sugar/dye). No HPCA
     * component, no research-station product and no computation hatch appears anywhere in the
     * ingredient graph — asserted by {@code SurvivalCraftingTests}.
     */
    private static void registerLuVRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // Cold-plate liquid rack casing: stainless plate over an aluminium cold plate, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("liquid_rack_casing"),
                new ItemStack(HyperClusterBlocks.LIQUID_RACK_CASING.get(), 4),
                "PAP",
                "ACA",
                "PAP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.StainlessSteel),
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // UPS battery casing: steel shell around a lapotron-grade cell, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("ups_battery_casing"),
                new ItemStack(HyperClusterBlocks.UPS_BATTERY_CASING.get(), 4),
                "PSP",
                "SCS",
                "PSP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'S', ChemicalHelper.get(TagPrefix.plate, GTMaterials.StainlessSteel),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // LuV liquid-cooled blade: a platinum-wired LuV circuit on silicon wafers in a coolant sleeve.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("luv_liquid_blade"),
                new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()),
                "WAW",
                "ACA",
                "WAW",
                'W', ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Platinum),
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // Tier III liquid-cooled rack controller: liquid casings around a LuV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("liquid_cooled_compute_rack"),
                HyperClusterMachines.LIQUID_COOLED_COMPUTE_RACK.asStack(1),
                "LCL",
                "EME",
                "LCL",
                'L', HyperClusterBlocks.LIQUID_RACK_CASING.get(),
                'E', GTCraftingComponents.EMITTER.get(LuV),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));

        // UPS array controller: battery casings, an LuV sensor and a LuV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("ups_power_array"),
                HyperClusterMachines.UPS_POWER_ARRAY.asStack(1),
                "UCU",
                "SMS",
                "UCU",
                'U', HyperClusterBlocks.UPS_BATTERY_CASING.get(),
                'S', GTCraftingComponents.SENSOR.get(LuV),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));

        // Tensor pretraining cluster controller: computer casing, LuV sensor/emitter and a hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("tensor_pretraining_cluster"),
                HyperClusterMachines.TENSOR_PRETRAINING_CLUSTER.asStack(1),
                "CEC",
                "SMS",
                "CEC",
                'C', GTBlocks.COMPUTER_CASING.get(),
                'E', GTCraftingComponents.EMITTER.get(LuV),
                'S', GTCraftingComponents.SENSOR.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));

        // Cloud offload node: an LuV sensor behind fine platinum wiring on an LuV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("cloud_offload_node"),
                HyperClusterMachines.CLOUD_OFFLOAD_NODE.asStack(1),
                "WCW",
                "FSF",
                "WCW",
                'W', gtItem("silicon_wafer"),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'F', ChemicalHelper.get(TagPrefix.wireFine, GTMaterials.Platinum),
                'S', GTCraftingComponents.SENSOR.get(LuV));

        // 0.6.8 — context compressor controller: tungsten-steel frames around a LuV hull with
        // compressor-grade pistons (an LuV emitter) and platinum wiring.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("context_compressor"),
                HyperClusterMachines.CONTEXT_COMPRESSOR.asStack(1),
                "PFP",
                "EMF",
                "PCP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.TungstenSteel),
                'F', ChemicalHelper.get(TagPrefix.frameGt, GTMaterials.TungstenSteel),
                'E', GTCraftingComponents.EMITTER.get(LuV),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.8 — KV Cache thermal fluid and the context compressor //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * The context compressor is a true recipe machine: hot KV Cache from a busy MoE router in,
     * dense compressed KV Cache out, {@value KvCacheRating#COMPRESS_CWUT} CWU/t through the
     * computation reception hatch on top of LuV power. The compressed fluid flows back two ways —
     * premium cold-plate fill for the racks (功耗优化) and the router's fast cold-start reserve
     * (持续推理吞吐), see {@link KvCacheRating}.
     */
    private static void registerContextCompressionRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        HyperClusterRecipeTypes.CONTEXT_COMPRESSION_RECIPES
                .recipeBuilder(HyperCluster.id("compress_kv_cache"))
                .inputFluids(HyperClusterFluids.KV_CACHE_THERMAL.getFluid(KvCacheRating.COMPRESS_INPUT_MB))
                .outputFluids(HyperClusterFluids.COMPRESSED_KV_CACHE.getFluid(KvCacheRating.COMPRESS_OUTPUT_MB))
                .CWUt(KvCacheRating.COMPRESS_CWUT)
                .EUt(GTValues.V[GTValues.LuV])
                .duration(100)
                .save(provider);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.1 — TB memory, optical fabric and MoE routing //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * 0.6.1 crafting stays inside what a vanilla GTCEu LuV player can build: IV/LuV circuits,
     * sensors, emitters, hulls, steel/tungsten-steel/stainless frames, aluminium and polyethylene.
     * No HPCA, research station or data-bank product appears anywhere.
     */
    private static void registerTopologyRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        // VRAM rack casing: steel shell over an aluminium cold plate, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("vram_rack_casing"),
                new ItemStack(HyperClusterBlocks.VRAM_RACK_CASING.get(), 4),
                "PAP",
                "ACA",
                "PAP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel),
                'A', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Aluminium),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // Optical switch casing: stainless shell with silver wiring and an IV circuit, 4 per craft.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("optical_switch_casing"),
                new ItemStack(HyperClusterBlocks.OPTICAL_SWITCH_CASING.get(), 4),
                "PWP",
                "WCW",
                "PWP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.StainlessSteel),
                'W', ChemicalHelper.get(TagPrefix.wireFine, GTMaterials.Silver),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // IV HBM module: a silicon wafer stack on a polyethylene carrier.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("iv_hbm_module"),
                new ItemStack(HyperClusterItems.IV_HBM_MODULE.get()),
                "WWW",
                "PCP",
                "WWW",
                'W', gtItem("silicon_wafer"),
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene),
                'C', GTCraftingComponents.CIRCUIT.get(IV));

        // LuV HBM module: four times the density, platinum wiring on a LuV circuit.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("luv_hbm_module"),
                new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()),
                "WWW",
                "PCP",
                "WWW",
                'W', gtItem("silicon_wafer"),
                'P', ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Platinum),
                'C', GTCraftingComponents.CIRCUIT.get(LuV));

        // Jailbreak patch card: a polyethylene shell around a fine silver mesh.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("jailbreak_card"),
                new ItemStack(HyperClusterItems.JAILBREAK_CARD.get()),
                "PPP",
                "PWP",
                "PPP",
                'P', ChemicalHelper.get(TagPrefix.plate, GTMaterials.Polyethylene),
                'W', ChemicalHelper.get(TagPrefix.wireFine, GTMaterials.Silver));

        // VRAM storage rack controller: memory casings around an LuV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("vram_storage_rack"),
                HyperClusterMachines.VRAM_STORAGE_RACK.asStack(1),
                "VCV",
                "EME",
                "VCV",
                'V', HyperClusterBlocks.VRAM_RACK_CASING.get(),
                'E', GTCraftingComponents.SENSOR.get(LuV),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));

        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("datacenter_hardware_hatch"),
                HyperClusterMachines.DATACENTER_HARDWARE_HATCH.asStack(1),
                " C ",
                "IMI",
                'C', GTCraftingComponents.CIRCUIT.get(IV),
                'I', GTCraftingComponents.CONVEYOR.get(IV),
                'M', GTCraftingComponents.HULL.get(IV));

        // Optical fabric switch controller: switch casings around an LuV hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("optical_fabric_switch"),
                HyperClusterMachines.OPTICAL_FABRIC_SWITCH.asStack(1),
                "OCO",
                "EME",
                "OCO",
                'O', HyperClusterBlocks.OPTICAL_SWITCH_CASING.get(),
                'E', GTCraftingComponents.EMITTER.get(LuV),
                'C', GTCraftingComponents.CIRCUIT.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));

        // MoE routing rack controller: computer casing, emitters and a circuit around a hull.
        VanillaRecipeHelper.addShapedRecipe(provider, true,
                HyperCluster.id("moe_router_rack"),
                HyperClusterMachines.MOE_ROUTER_RACK.asStack(1),
                "CEC",
                "EME",
                "CEC",
                'C', GTBlocks.COMPUTER_CASING.get(),
                'E', GTCraftingComponents.EMITTER.get(LuV),
                'M', GTCraftingComponents.HULL.get(LuV));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 — metallurgy + assembly: the four single-block telemetry hosts //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Every batch of the four 0.6.6 telemetry demonstrators mirrors a GTCEu 7.4.0 recipe of its
     * host machine one-for-one, in the four circuit variants every telemetry machine has: base
     * (#1), chip (#2, not consumed), LoRA (#3, not consumed) and aligned chip (#4, not consumed).
     * Each adds one chanced by-product so the LoRA variant has a rare yield to raise; the listed
     * LoRA chance is the rank-I figure a higher-rank card scales up.
     *
     * <ul>
     * <li>EV Telemetry Arc Furnace — {@code arc_furnace/tempered_glass} (32 EU/t × 60t): the chip
     * doubles the tempered glass, the aligned chip runs at 24 EU/t.</li>
     * <li>EV Telemetry Assembler — {@code assembler/stable_titanium_casing} (16 EU/t × 50t): the
     * chip halves the fluid pipes, the aligned chip runs at 12 EU/t.</li>
     * <li>IV Telemetry Circuit Assembler — {@code circuit_assembler/electronic_circuit_lv}
     * (16 EU/t × 200t): the chip halves the resistors, the aligned chip runs at 12 EU/t.</li>
     * <li>IV Telemetry Laser Engraver — {@code laser_engraver/engrave_ilc_silicon} (128 EU/t ×
     * 900t): the chip halves the engraving time, the aligned chip runs at 96 EU/t.</li>
     * </ul>
     */
    private static void registerIndustryTelemetryRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        ItemStack glassBlock = ChemicalHelper.get(TagPrefix.block, GTMaterials.Glass);
        ItemStack temperedGlass = GTBlocks.CASING_TEMPERED_GLASS.asStack(1);

        variant(HyperClusterRecipeTypes.TELEMETRY_METALLURGY_RECIPES
                .recipeBuilder(HyperCluster.id("tempered_glass"))
                .inputItems(glassBlock)
                .outputItems(temperedGlass)
                .chancedOutput(TagPrefix.dust, GTMaterials.Silicon, "1/3", 0), TelemetryDomain.METALLURGY, 1)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_METALLURGY_RECIPES
                .recipeBuilder(HyperCluster.id("tempered_glass_chip"))
                .inputItems(glassBlock)
                .outputItems(temperedGlass.copyWithCount(2))
                .chancedOutput(TagPrefix.dust, GTMaterials.Silicon, "1/3", 0), TelemetryDomain.METALLURGY, 2)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_METALLURGY_RECIPES
                .recipeBuilder(HyperCluster.id("tempered_glass_lora"))
                .inputItems(glassBlock)
                .outputItems(temperedGlass)
                .chancedOutput(TagPrefix.dust, GTMaterials.Silicon, "2/3", 0), TelemetryDomain.METALLURGY, 3)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_METALLURGY_RECIPES
                .recipeBuilder(HyperCluster.id("tempered_glass_aligned"))
                .inputItems(glassBlock)
                .outputItems(temperedGlass)
                .chancedOutput(TagPrefix.dust, GTMaterials.Silicon, "1/3", 0)
                .EUt(24), TelemetryDomain.METALLURGY, 4)
                .save(provider);

        int casings = ConfigHolder.INSTANCE.recipes.casingsPerCraft;
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("stable_titanium_casing"))
                .inputItems(TagPrefix.rotor, GTMaterials.Titanium, 2)
                .inputItems(TagPrefix.pipeNormalFluid, GTMaterials.Titanium, 4)
                .inputItems(GTBlocks.CASING_TITANIUM_STABLE.asStack(1))
                .outputItems(GTBlocks.CASING_ENGINE_INTAKE.asStack(casings))
                .chancedOutput(TagPrefix.screw, GTMaterials.Titanium, 2, "1/3", 0)
                .duration(50), TelemetryDomain.ASSEMBLY, 1)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("stable_titanium_casing_chip"))
                .inputItems(TagPrefix.rotor, GTMaterials.Titanium, 2)
                .inputItems(TagPrefix.pipeNormalFluid, GTMaterials.Titanium, 2)
                .inputItems(GTBlocks.CASING_TITANIUM_STABLE.asStack(1))
                .outputItems(GTBlocks.CASING_ENGINE_INTAKE.asStack(casings))
                .chancedOutput(TagPrefix.screw, GTMaterials.Titanium, 2, "1/3", 0)
                .duration(50), TelemetryDomain.ASSEMBLY, 2)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("stable_titanium_casing_lora"))
                .inputItems(TagPrefix.rotor, GTMaterials.Titanium, 2)
                .inputItems(TagPrefix.pipeNormalFluid, GTMaterials.Titanium, 4)
                .inputItems(GTBlocks.CASING_TITANIUM_STABLE.asStack(1))
                .outputItems(GTBlocks.CASING_ENGINE_INTAKE.asStack(casings))
                .chancedOutput(TagPrefix.screw, GTMaterials.Titanium, 2, "2/3", 0)
                .duration(50), TelemetryDomain.ASSEMBLY, 3)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("stable_titanium_casing_aligned"))
                .inputItems(TagPrefix.rotor, GTMaterials.Titanium, 2)
                .inputItems(TagPrefix.pipeNormalFluid, GTMaterials.Titanium, 4)
                .inputItems(GTBlocks.CASING_TITANIUM_STABLE.asStack(1))
                .outputItems(GTBlocks.CASING_ENGINE_INTAKE.asStack(casings))
                .chancedOutput(TagPrefix.screw, GTMaterials.Titanium, 2, "1/3", 0)
                .EUt(12).duration(50), TelemetryDomain.ASSEMBLY, 4)
                .save(provider);

        int circuits = ConfigHolder.INSTANCE.recipes.harderCircuitRecipes ? 1 : 2;
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("electronic_circuit_lv"))
                .inputItems(GTItems.BASIC_CIRCUIT_BOARD.get())
                .inputItems(CustomTags.RESISTORS, 2)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.RedAlloy, 2)
                .inputItems(CustomTags.ULV_CIRCUITS, 2)
                .outputItems(GTItems.ELECTRONIC_CIRCUIT_LV.get(), circuits)
                .chancedOutput(GTItems.ELECTRONIC_CIRCUIT_LV.get(), "1/3", 0), TelemetryDomain.ASSEMBLY, 1)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("electronic_circuit_lv_chip"))
                .inputItems(GTItems.BASIC_CIRCUIT_BOARD.get())
                .inputItems(CustomTags.RESISTORS, 1)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.RedAlloy, 2)
                .inputItems(CustomTags.ULV_CIRCUITS, 2)
                .outputItems(GTItems.ELECTRONIC_CIRCUIT_LV.get(), circuits)
                .chancedOutput(GTItems.ELECTRONIC_CIRCUIT_LV.get(), "1/3", 0), TelemetryDomain.ASSEMBLY, 2)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("electronic_circuit_lv_lora"))
                .inputItems(GTItems.BASIC_CIRCUIT_BOARD.get())
                .inputItems(CustomTags.RESISTORS, 2)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.RedAlloy, 2)
                .inputItems(CustomTags.ULV_CIRCUITS, 2)
                .outputItems(GTItems.ELECTRONIC_CIRCUIT_LV.get(), circuits)
                .chancedOutput(GTItems.ELECTRONIC_CIRCUIT_LV.get(), "2/3", 0), TelemetryDomain.ASSEMBLY, 3)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("electronic_circuit_lv_aligned"))
                .inputItems(GTItems.BASIC_CIRCUIT_BOARD.get())
                .inputItems(CustomTags.RESISTORS, 2)
                .inputItems(TagPrefix.cableGtSingle, GTMaterials.RedAlloy, 2)
                .inputItems(CustomTags.ULV_CIRCUITS, 2)
                .outputItems(GTItems.ELECTRONIC_CIRCUIT_LV.get(), circuits)
                .chancedOutput(GTItems.ELECTRONIC_CIRCUIT_LV.get(), "1/3", 0)
                .EUt(12), TelemetryDomain.ASSEMBLY, 4)
                .save(provider);

        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_ilc_silicon"))
                .inputItems(GTItems.SILICON_WAFER.get())
                .notConsumable(TagPrefix.lens, MarkerMaterials.Color.Red)
                .outputItems(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get())
                .chancedOutput(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get(), "1/3", 0)
                .EUt(128).duration(900), TelemetryDomain.ASSEMBLY, 1)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_ilc_silicon_chip"))
                .inputItems(GTItems.SILICON_WAFER.get())
                .notConsumable(TagPrefix.lens, MarkerMaterials.Color.Red)
                .outputItems(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get())
                .chancedOutput(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get(), "1/3", 0)
                .EUt(128).duration(450), TelemetryDomain.ASSEMBLY, 2)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_ilc_silicon_lora"))
                .inputItems(GTItems.SILICON_WAFER.get())
                .notConsumable(TagPrefix.lens, MarkerMaterials.Color.Red)
                .outputItems(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get())
                .chancedOutput(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get(), "2/3", 0)
                .EUt(128).duration(900), TelemetryDomain.ASSEMBLY, 3)
                .save(provider);
        variant(HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES
                .recipeBuilder(HyperCluster.id("engrave_ilc_silicon_aligned"))
                .inputItems(GTItems.SILICON_WAFER.get())
                .notConsumable(TagPrefix.lens, MarkerMaterials.Color.Red)
                .outputItems(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get())
                .chancedOutput(GTItems.INTEGRATED_LOGIC_CIRCUIT_WAFER.get(), "1/3", 0)
                .EUt(96).duration(900), TelemetryDomain.ASSEMBLY, 4)
                .save(provider);
    }

    /**
     * Adds a telemetry demonstrator variant's programmed circuit and its (not consumed) catalyst:
     * #2 the domain edge chip, #3 the domain LoRA card, #4 the aligned domain edge chip.
     */
    private static GTRecipeBuilder variant(GTRecipeBuilder builder, TelemetryDomain domain, int circuit) {
        builder.circuitMeta(circuit);
        switch (circuit) {
            case 2 -> builder.notConsumable(new ItemStack(domain.edgeChip()));
            case 3 -> builder.notConsumable(new ItemStack(domain.loraCard()));
            case 4 -> builder.notConsumable(new ItemStack(domain.alignedChip()));
            default -> {}
        }
        return builder;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 — red-team bay: poison cleanse, certification, jailbreak mining //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * The red-team sandbox's 0.6.6 rounds. Four groups, told apart by recipe id:
     *
     * <ul>
     * <li><b>清毒</b> ({@code cleanse_<domain>_dataset}): a high-purity dataset plus one corrupted
     * noise comes back clean — the poisoned-sample flag is gone. {@code patch_*_lora_card} does the
     * same for a card that was already engraved (two noise).</li>
     * <li><b>Security certification</b> ({@code certify_module_c/b/a}, circuits #1–#3): the weights
     * kept in the bus are the not-consumed template; one blank carrier and the adversarial samples
     * mint a certified copy (A also needs a golden dataset). Written by RedTeamRecipeLogic.</li>
     * <li><b>Jailbreak mining</b> ({@code jailbreak_mining}, circuit #1; {@code _card}, circuit #2
     * plus a not-consumed jailbreak patch card): corrupted noise against the cloud models through
     * the bound API credential card. The round's Tokens are held up front and a finished round may
     * trip the account's 429 ban cooldown; the finds are rolled by the recipe's chances.</li>
     * </ul>
     */
    private static void registerRedTeamExpansionRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        GTRecipeType redTeam = HyperClusterRecipeTypes.RED_TEAM_TESTING_RECIPES;
        ItemStack noise = new ItemStack(HyperClusterItems.CORRUPTED_NOISE.get());

        for (TelemetryDomain domain : TelemetryDomain.values()) {
            redTeam.recipeBuilder(HyperCluster.id("cleanse_" + domain.id() + "_dataset"))
                    .inputItems(new ItemStack(domain.dataset()))
                    .inputItems(noise.copyWithCount(1))
                    .outputItems(new ItemStack(domain.dataset()))
                    .save(provider);
            redTeam.recipeBuilder(HyperCluster.id("patch_" + domain.id() + "_lora_card"))
                    .inputItems(new ItemStack(domain.loraCard()))
                    .inputItems(noise.copyWithCount(2))
                    .outputItems(new ItemStack(domain.loraCard()))
                    .save(provider);
        }
        redTeam.recipeBuilder(HyperCluster.id("patch_merged_lora_card"))
                .inputItems(new ItemStack(HyperClusterItems.MERGED_LORA_CARD.get()))
                .inputItems(noise.copyWithCount(2))
                .outputItems(new ItemStack(HyperClusterItems.MERGED_LORA_CARD.get()))
                .save(provider);

        ItemStack module = new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get());
        redTeam.recipeBuilder(HyperCluster.id("certify_module_c"))
                .notConsumable(module)
                .inputItems(noise.copyWithCount(2))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(module.copyWithCount(1))
                .circuitMeta(1)
                .save(provider);
        redTeam.recipeBuilder(HyperCluster.id("certify_module_b"))
                .notConsumable(module)
                .inputItems(noise.copyWithCount(4))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(module.copyWithCount(1))
                .circuitMeta(2)
                .save(provider);
        redTeam.recipeBuilder(HyperCluster.id("certify_module_a"))
                .notConsumable(module)
                .inputItems(noise.copyWithCount(8))
                .inputItems(new ItemStack(HyperClusterItems.GOLDEN_DATASET.get()))
                .inputItems(new ItemStack(HyperClusterItems.BLANK_CARRIER.get()))
                .outputItems(module.copyWithCount(1))
                .circuitMeta(3)
                .save(provider);

        ItemStack credential = new ItemStack(HyperClusterItems.API_CREDENTIAL_CARD.get());
        ItemStack clue = new ItemStack(HyperClusterItems.CLOSED_SOURCE_CLUE.get());
        ItemStack fragment = new ItemStack(HyperClusterItems.JAILBREAK_FRAGMENT.get());
        redTeam.recipeBuilder(HyperCluster.id("jailbreak_mining"))
                .inputItems(noise.copyWithCount(4))
                .notConsumable(credential)
                .circuitMeta(1)
                .chancedOutput(clue, "1/" + dev.hypercluster.common.cloud.JailbreakPlan.CLUE_ONE_IN, 0)
                .chancedOutput(fragment, "1/" + dev.hypercluster.common.cloud.JailbreakPlan.FRAGMENT_ONE_IN, 0)
                .save(provider);
        redTeam.recipeBuilder(HyperCluster.id("jailbreak_mining_card"))
                .inputItems(noise.copyWithCount(4))
                .notConsumable(credential)
                .notConsumable(new ItemStack(HyperClusterItems.JAILBREAK_CARD.get()))
                .circuitMeta(2)
                .chancedOutput(clue, "1/" + dev.hypercluster.common.cloud.JailbreakPlan.CARD_CLUE_ONE_IN, 0)
                .chancedOutput(fragment,
                        "1/" + dev.hypercluster.common.cloud.JailbreakPlan.CARD_FRAGMENT_ONE_IN, 0)
                .save(provider);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 — survival crafting of the four telemetry demonstrators //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Each demonstrator is the plain GTCEu machine upgraded in place with a tier sensor, a second
     * tier circuit and tier cabling — the same shape as the 0.1 ore washer and the 0.2 chemical
     * reactor. Vanilla machines, glass, circuits, sensors and cables only: no HPCA, no research
     * station product.
     */
    private static void registerIndustrySurvivalRecipes(java.util.function.Consumer<FinishedRecipe> provider) {
        telemetryUpgrade(provider, "ev_telemetry_arc_furnace",
                HyperClusterMachines.EV_TELEMETRY_ARC_FURNACE, GTMachines.ARC_FURNACE[EV], EV);
        telemetryUpgrade(provider, "ev_telemetry_assembler",
                HyperClusterMachines.EV_TELEMETRY_ASSEMBLER, GTMachines.ASSEMBLER[EV], EV);
        telemetryUpgrade(provider, "iv_telemetry_circuit_assembler",
                HyperClusterMachines.IV_TELEMETRY_CIRCUIT_ASSEMBLER, GTMachines.CIRCUIT_ASSEMBLER[IV], IV);
        telemetryUpgrade(provider, "iv_telemetry_laser_engraver",
                HyperClusterMachines.IV_TELEMETRY_LASER_ENGRAVER, GTMachines.LASER_ENGRAVER[IV], IV);
    }

    private static void telemetryUpgrade(java.util.function.Consumer<FinishedRecipe> provider, String name,
                                         com.gregtechceu.gtceu.api.machine.MachineDefinition telemetry,
                                         com.gregtechceu.gtceu.api.machine.MachineDefinition vanilla, int tier) {
        VanillaRecipeHelper.addShapedRecipe(provider, true, HyperCluster.id(name), telemetry.asStack(1),
                " S ",
                "CMC",
                "GWG",
                'S', GTCraftingComponents.SENSOR.get(tier),
                'C', GTCraftingComponents.CIRCUIT.get(tier),
                'M', vanilla.asStack(1),
                'G', Items.GLASS,
                'W', GTCraftingComponents.CABLE.get(tier));
    }
}
