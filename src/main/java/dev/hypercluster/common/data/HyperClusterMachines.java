package dev.hypercluster.common.data;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;

import net.minecraft.resources.ResourceLocation;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.client.renderer.MoeScreenRender;
import dev.hypercluster.common.machine.DataScrubbingTowerMachine;
import dev.hypercluster.common.machine.DomainTelemetryMachine;
import dev.hypercluster.common.machine.LoraEngravingChamberMachine;
import dev.hypercluster.common.machine.MicroBurnerMachine;
import dev.hypercluster.common.machine.RedTeamSandboxMachine;
import dev.hypercluster.common.machine.TelemetryChemicalReactorMachine;
import dev.hypercluster.common.machine.TelemetryHatchMachine;
import dev.hypercluster.common.machine.TelemetryMachine;
import dev.hypercluster.common.machine.TelemetryOreWasherMachine;
import dev.hypercluster.common.machine.cloud.ApiSatelliteStationMachine;
import dev.hypercluster.common.machine.cloud.LocalFallbackGatewayMachine;
import dev.hypercluster.common.machine.datacenter.AirCooledComputeRackMachine;
import dev.hypercluster.common.machine.datacenter.ContextCompressorMachine;
import dev.hypercluster.common.machine.datacenter.DatacenterHardwareHatchMachine;
import dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine;
import dev.hypercluster.common.machine.datacenter.LiquidCooledComputeRackMachine;
import dev.hypercluster.common.machine.datacenter.OpticalFabricSwitchMachine;
import dev.hypercluster.common.machine.datacenter.PrecisionCracMachine;
import dev.hypercluster.common.machine.datacenter.VramStorageRackMachine;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.machine.training.CloudOffloadNodeMachine;
import dev.hypercluster.common.machine.training.TensorPretrainingClusterMachine;
import dev.hypercluster.common.machine.training.UpsPowerArrayMachine;

import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.BACK;
import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.RIGHT;
import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.UP;
import static com.gregtechceu.gtceu.common.data.machines.GTMachineUtils.defaultTankSizeFunction;

/**
 * GregTech HyperCluster machines.
 *
 * <ul>
 * <li>{@code hypercluster:hv_micro_burner} — the HV Micro Burner burning telemetry logs/datasets
 * and blank carriers into domain edge chips.</li>
 * <li>{@code hypercluster:hv_telemetry_ore_washer} — the own HV Telemetry Ore Washer (0.1).
 * Mirrors the base wash recipe and the chip-enhanced wash recipe of
 * {@code hypercluster:telemetry_ore_washing} and keeps a precise, IO.OUT-verified telemetry log
 * buffer.</li>
 * <li>{@code hypercluster:ev_telemetry_chemical_reactor} (0.2) — the own EV Telemetry Chemical
 * Reactor. Same settlement architecture, chemical domain: every settled batch of the mirrored
 * {@code gtceu:chemical_reactor/indium_concentrate_separation} recipe (circuit #1) or its
 * chip-enhanced counterpart deposits one chemical telemetry log.</li>
 * <li>{@code hypercluster:data_scrubbing_tower} (0.2) — the EV Data Scrubbing Tower: since 0.5 a
 * large 5×9×5 tiered non-matchbox multiblock (clean-stainless pedestal, cleanroom-glass
 * fractionating body around a titanium pipe core with free-standing corner frame columns,
 * grated heat cap) fractionating raw telemetry logs into high-purity domain datasets, clean
 * datasets and corrupted noise, and recycling corrupted noise into raw silicon.</li>
 * </ul>
 */
public final class HyperClusterMachines {

    public static MachineDefinition HV_MICRO_BURNER;
    public static MachineDefinition HV_TELEMETRY_ORE_WASHER;
    public static MachineDefinition HV_TELEMETRY_HATCH;
    public static MachineDefinition EV_TELEMETRY_CHEMICAL_REACTOR;
    public static MultiblockMachineDefinition DATA_SCRUBBING_TOWER;
    public static MultiblockMachineDefinition LORA_ENGRAVING_CHAMBER;
    public static MultiblockMachineDefinition RED_TEAM_SANDBOX;
    public static MultiblockMachineDefinition AIR_COOLED_COMPUTE_RACK;
    public static MultiblockMachineDefinition PRECISION_CRAC;
    public static MachineDefinition IV_INFERENCE_HATCH;
    public static MultiblockMachineDefinition API_SATELLITE_STATION;
    public static MachineDefinition LOCAL_FALLBACK_GATEWAY;
    // 0.6 — LuV smart compute and training.
    public static MultiblockMachineDefinition LIQUID_COOLED_COMPUTE_RACK;
    public static MultiblockMachineDefinition UPS_POWER_ARRAY;
    public static MultiblockMachineDefinition TENSOR_PRETRAINING_CLUSTER;
    public static MachineDefinition CLOUD_OFFLOAD_NODE;
    // 0.6.1 — machine-room topology completion + TB memory + model deployment.
    public static MultiblockMachineDefinition VRAM_STORAGE_RACK;
    // 0.6.8 — the context compressor: hot KV Cache back into dense compressed KV Cache (LuV).
    public static MultiblockMachineDefinition CONTEXT_COMPRESSOR;
    public static MultiblockMachineDefinition OPTICAL_FABRIC_SWITCH;
    public static MultiblockMachineDefinition MOE_ROUTER_RACK;
    public static MachineDefinition DATACENTER_HARDWARE_HATCH;
    // 0.6.6 — the metallurgy and assembly telemetry demonstrators (single-block hosts of the
    // two new domains; EBF / alloy blast smelter / vacuum freezer / assembly line are covered by
    // the HV telemetry hatch).
    public static MachineDefinition EV_TELEMETRY_ARC_FURNACE;
    public static MachineDefinition EV_TELEMETRY_ASSEMBLER;
    public static MachineDefinition IV_TELEMETRY_CIRCUIT_ASSEMBLER;
    public static MachineDefinition IV_TELEMETRY_LASER_ENGRAVER;

    private HyperClusterMachines() {}

    /** Called from {@code IGTAddon#initializeAddon()}. */
    public static void init() {
        // GTCEu froze its MACHINES registry during GTMachines.init(); same unfreeze/refreeze
        // pattern as for recipe types and blocks/items, re-freezed after our definitions load.
        com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.unfreeze();
        try {
            initMachines();
            registerRenderStates();
        } finally {
            com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.freeze();
        }
    }

    private static void initMachines() {
        initLuvMachines();
        initTopologyMachines();
        // English entries for machine tooltips, recipe type categories and buffer hints.
        // (zh_cn is maintained manually under assets/hypercluster/lang/zh_cn.json.)
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.hv_micro_burner.tooltip",
                "Burns edge chips from telemetry logs and high-purity domain datasets on blank carriers.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.hv_telemetry_ore_washer.tooltip",
                "Settles telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ev_telemetry_chemical_reactor.tooltip",
                "Settles chemical telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed, half the aluminium dust).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.data_scrubbing_tower.tooltip",
                "Fractions raw telemetry logs into high-purity datasets. Also formats corrupted noise back into raw silicon.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.micro_burner", "Micro Burner");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_ore_washing", "Telemetry Ore Washing");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_chemical_processing",
                "Telemetry Chemical Processing");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.data_scrubbing", "Data Scrubbing");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.tooltip",
                "Engraves domain LoRA cards from high-purity datasets plus golden samples on blank carriers.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.tooltip",
                "Red-teams ordinary edge chips against corrupted noise. Validated chips come out aligned.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.lora_engraving", "LoRA Engraving");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.red_team_testing", "Red-Team Testing");
        // 0.6.6 — the chamber's family / rank settings and its batch contracts.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.family",
                "Family: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.family.tooltip",
                "The open-weight family every card engraved here is bound to; a card only takes effect on a model of its family.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.rank", "Rank: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.rank.tooltip",
                "Card rank: higher ranks raise the by-product bonus and reserve more VRAM.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.working", "Engraving");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.progress",
                "Engraving: %s / %s ticks");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.lora_engraving_chamber.backdoor_warning",
                "Poisoned dataset: this batch's card carries a backdoor — cleanse the dataset in the red-team sandbox first.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.working", "Red-teaming");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.status.no_credential",
                "Jailbreak mining needs a bound API credential card in the import bus.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.status.banned",
                "429 ban cooldown: the account is refused new cloud rounds and jailbreak rounds.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.status.no_funds",
                "Insufficient Tokens: the round costs %s and was not started.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.red_team_sandbox.status.tripped",
                "The provider noticed: the account's 429 cooldown has been tripped.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.lora",
                "LoRA cards: %s effective / %s foreign-family (idle)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.cert",
                "Red-team certification: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.backdoor",
                "Backdoored LoRA resident: +%s EU/t (extra draw, weaker bonus, scrap noise).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.api",
                "API serving: %s Tokens/tick at certification %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_buffer.tooltip",
                "Telemetry log buffer: %s / %s. One log per settled batch.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_buffer.full",
                "Buffer full: further settled batches drop their logs.");

        // 0.3 — IV datacenter machines, slots and settlement lines.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.tooltip",
                "Tier I air-cooled compute rack: 4 IV compute blades give up to 24 CWU/t through optical pipes.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.label.blades",
                "Compute blades");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.label.snack", "Snack");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.blade_slot",
                "IV compute blade slot: 6 CWU/t per blade.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.snack_slot",
                "Green snack pack: keep the machine room tidy (-5% total EU/t, config-gated).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.providing",
                "Providing computation");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.computation",
                "Computation: %s / %s CWU/t");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.room",
                "Room rating: Tier %s (environment %s)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.pue",
                "PUE: %s (IT %s EU/t + cooling %s EU/t)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.standby",
                "Standby: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.snack_bonus",
                "Snack pack bonus active: -5% total EU/t.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.derate.none",
                "Providing computation.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.derate.paused",
                "Derated to 0 CWU/t: rack paused (soft mallet).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.derate.maintenance",
                "Derated to 0 CWU/t: maintenance problems unfixed.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.derate.no_blades",
                "Derated to 0 CWU/t: no compute blades inserted.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.air_cooled_compute_rack.derate.low_power",
                "Derated to 0 CWU/t: not enough energy.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.tooltip",
                "IV inference coprocessor hatch: pulls real CWU/t through optical pipes to run boosted tower recipes (25%/50% less EU/t).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.hv_telemetry_hatch.label.buffer", "Telemetry logs");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.offline",
                "Connect a powered GLM router to inspect this machine.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.none", "GLM: Operating normally.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.insufficient_energy", "GLM: Insufficient energy.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.missing_input_or_no_recipe",
                "GLM: Missing inputs or no matching recipe.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.output_full", "GLM: Output bus or hatch full.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.maintenance_issue", "GLM: Maintenance required.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.diagnosis.suspended", "GLM: Machine paused or disabled.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.select_model", "Cycle local model");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.selected", "Selected model: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.diagnostics",
                "Active alerts: %s · Latest: %s");
        HyperCluster.REGISTRATE.addRawLang("config.jade.plugin_hypercluster.shutdown_diagnosis",
                "HyperCluster shutdown diagnosis");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.label.chip",
                "Inference chip or LoRA");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.chip_slot",
                "Domain chip or LoRA. Higher-tier hosts need more CWU/t.");
        // 0.6.7 · hybrid cloud inference: the jailbreak column and the uplink status lines.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.label.jailbreak",
                "Jailbreak");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.jailbreak_slot",
                "Jailbreak card: unlocks a morally refusing closed-source model (GPT-1145) for hybrid batches.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.none",
                "Cloud: no uplink resolved yet.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.linked",
                "Cloud: linked.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.no_link",
                "Cloud: no station on the raised floor or on a fiber cable.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.no_account",
                "Cloud %s (%s): the station has no API credential card.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.banned",
                "Cloud %s (%s): 429 ban cooldown — the account is blocked.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.rate_limited_429",
                "Cloud %s (%s): 429 concurrency ceiling reached.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.model_retired",
                "Cloud %s (%s): model retired (past its Leaving Soon countdown).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.refused",
                "Cloud %s (%s): the model morally refuses — insert a jailbreak card.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.insufficient_funds",
                "Cloud %s (%s): not enough Tokens for one batch.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.sky_blocked",
                "Cloud %s (%s): the station's feed horn is occluded.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.route.floor",
                "raised floor");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.route.cable",
                "fiber cable");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_inference_hatch.cloud.serving",
                "Cloud %s via %s: %s batches, %s ticks covered");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.hybrid",
                "Hybrid fallbacks absorbed: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.precision_crac.tooltip",
                "Precision CRAC: a running unit within 8 blocks upgrades a compute rack room to Tier II (PUE 1.45).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.precision_crac.running",
                "Cooling");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.precision_crac.power",
                "Blower draw: %s");

        // 0.4 — the API satellite ground station: the closed-source cloud.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.tooltip",
                "IV closed-source cloud ground station: opens Token accounts, buys high-purity datasets through an item import bus and runs billable cloud service rounds (LV/MV power, feed horn must see open sky).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.label.credential", "API key");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.label.card", "Token");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.credential_slot",
                "API credential card: binds the account this station operates on (first open anywhere grants the welcome Tokens).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.card_slot",
                "Token credit card slot: deposit / withdraw Tokens between the card and the bound account.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.deposit",
                "Deposit");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.deposit.tooltip",
                "Deposit: move the card's whole Token value into the bound account.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.withdraw",
                "Withdraw");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.withdraw.tooltip",
                "Withdraw: move the account's whole balance onto the card.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.batch.tooltip",
                "Batch mode: duration x2, Token bill x0.5 (stacks with the prompt-cache discount).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.tier.tooltip",
                "Inference tier: Medium (x1 price, x1 speed) or Extra High (x2 price, x0.5 duration).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.model.tooltip",
                "Cloud model: cycles the catalog. Retired models refuse cloud rounds.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.tier.medium", "Medium");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.tier.extra_high",
                "Extra High");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.working",
                "Cloud round running");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.card_bound",
                "API credential card bound to %s.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.balance",
                "Balance: %s Tokens | account Tier %s (%s concurrent)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.model_line",
                "Model: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.model_line.leaving_soon",
                "Model: %s — Leaving Soon, %s game day(s) left");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.model_line.retired",
                "Model: %s — RETIRED (offline)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.round.cloud",
                "Cloud round: %s Tokens | %s / %s ticks (%s left)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.round.fallback",
                "Local fallback round: no billing | %s / %s ticks (%s left)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.none", "");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.no_credential",
                "Insert an API credential card to open the account.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.no_input",
                "Feed a clean dataset into the item import bus to start a cloud round.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.output_blocked",
                "Waiting for space in the item export bus.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.sky_blocked",
                "Uplink refused: the feed horn must see open sky.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.model_offline",
                "Model offline (past its Leaving Soon countdown) — cloud rounds blocked.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.rate_limited_429",
                "429: over the account's concurrent-round ceiling — new rounds paused.");
        // 0.6.6: a ban cooldown tripped by jailbreak mining blocks the account at every station.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.banned",
                "429 ban cooldown: %s s left — cloud rounds are refused.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.insufficient_funds",
                "Insufficient Token balance: the round was not started.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.low_power",
                "Low power: the active round is paused.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.status.paused",
                "Paused (soft mallet).");
        // 0.6.8 — distillation mode, the credential rack and the model-extraction watch.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.distill.off",
                "Distill: OFF");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.distill.on",
                "Distill: ON");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.distill.tooltip",
                "Distillation mode: spend more Tokens asking the closed-source model for watermarked synthetic data (one clean dataset per round). Rapid rounds raise suspicion — at the limit the provider trips a 403 account ban. Ordinary cloud rounds wash suspicion off; several bound cards rotate automatically.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.active_credential",
                "Credential #%s active");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.active_credential.tooltip",
                "The bound card whose account this station operates on. Banned or suspicious accounts are rotated away from automatically while cleaner cards are inserted.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.suspicion",
                "Extraction suspicion: %s / %s (streak %s)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.banned403",
                "403 account ban: %s s left — the model-extraction watch caught this account.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.round.distill",
                "Distilled round: %s Tokens | %s / %s ticks (%s left)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.api_satellite_station.round.fallback_distill",
                "Local distilled round (no watermark): %s / %s ticks (%s left)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cloud.model.omni_flash", "OmniFlash-72B");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cloud.model.legacy_llama", "LegacyLlama-8B");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.tooltip",
                "IV local fallback gateway: attached to a satellite station it takes over rounds blocked by 429 limits, empty Token balances or retired models, running them locally at degraded speed with no billing.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.title",
                "Local Fallback Gateway");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.standby",
                "Standing by: rounds blocked by 429 / funds / retired models run here locally.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.idle",
                "Idle: attach me to a satellite station's frame.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.local_fallback_gateway.rounds",
                "Fallback rounds completed: %s");

        // P03 — HV Micro Burner: logging chain (telemetry log + blank carrier -> edge chip).
        HV_MICRO_BURNER = HyperCluster.REGISTRATE
                .machine("hv_micro_burner",
                        holder -> new MicroBurnerMachine(holder, GTValues.HV, defaultTankSizeFunction))
                .tier(GTValues.HV)
                .langValue("HV Micro Burner")
                .editableUI(SimpleTieredMachine.EDITABLE_UI_CREATOR
                        .apply(HyperCluster.id("micro_burner"), HyperClusterRecipeTypes.MICRO_BURNER_RECIPES))
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.MICRO_BURNER_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .workableTieredHullModel(HyperCluster.id("block/machines/micro_burner"))
                .tooltips(GTMachineUtils.workableTiered(GTValues.HV, GTValues.V[GTValues.HV],
                        GTValues.V[GTValues.HV] * 64L, HyperClusterRecipeTypes.MICRO_BURNER_RECIPES, 0L, true))
                .register();

        // P04 — own HV Telemetry Ore Washer with precise settlement + log buffer.
        HV_TELEMETRY_ORE_WASHER = HyperCluster.REGISTRATE
                .machine("hv_telemetry_ore_washer",
                        holder -> new TelemetryOreWasherMachine(holder, GTValues.HV, defaultTankSizeFunction))
                .tier(GTValues.HV)
                .langValue("HV Telemetry Ore Washer")
                .editableUI(TelemetryOreWasherMachine.EDITABLE_UI_CREATOR
                        .apply(HyperCluster.id("telemetry_ore_washer"),
                                HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES))
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .workableTieredHullModel(HyperCluster.id("block/machines/telemetry_ore_washer"))
                .tooltips(GTMachineUtils.workableTiered(GTValues.HV, GTValues.V[GTValues.HV],
                        GTValues.V[GTValues.HV] * 64L, HyperClusterRecipeTypes.TELEMETRY_ORE_WASHING_RECIPES,
                        defaultTankSizeFunction.applyAsInt(GTValues.HV), true))
                .register();

        HV_TELEMETRY_HATCH = HyperCluster.REGISTRATE
                .machine("hv_telemetry_hatch", TelemetryHatchMachine::new)
                .tier(GTValues.HV)
                .langValue("HV Telemetry Hatch")
                .rotationState(RotationState.ALL)
                .abilities(PartAbility.EXPORT_ITEMS)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE)
                .workableTieredHullModel(HyperCluster.id("block/machines/telemetry_ore_washer"))
                .register();

        // 0.2 — own EV Telemetry Chemical Reactor: same settlement architecture, chemical domain.
        // Benchmark whitelist recipe: the mirrored indium_concentrate_separation (circuit #1),
        // chip variant on circuit #2 keeps the chip retrievable and halves the aluminium dust.
        EV_TELEMETRY_CHEMICAL_REACTOR = HyperCluster.REGISTRATE
                .machine("ev_telemetry_chemical_reactor",
                        holder -> new TelemetryChemicalReactorMachine(holder, GTValues.EV,
                                defaultTankSizeFunction))
                .tier(GTValues.EV)
                .langValue("EV Telemetry Chemical Reactor")
                .editableUI(TelemetryChemicalReactorMachine.EDITABLE_UI_CREATOR
                        .apply(HyperCluster.id("telemetry_chemical_reactor"),
                                HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES))
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .workableTieredHullModel(HyperCluster.id("block/machines/telemetry_chemical_reactor"))
                .tooltips(GTMachineUtils.workableTiered(GTValues.EV, GTValues.V[GTValues.EV],
                        GTValues.V[GTValues.EV] * 64L, HyperClusterRecipeTypes.TELEMETRY_CHEMICAL_PROCESSING_RECIPES,
                        defaultTankSizeFunction.applyAsInt(GTValues.EV), true))
                .register();

        // 0.6.6 — the metallurgy and assembly telemetry demonstrators.
        initIndustryTelemetryMachines();

        // 0.2 (0.5 reshape) — EV Data Scrubbing Tower: a large 5×9×5 tiered non-matchbox tower.
        // Bottom 5×2×5 clean-stainless pedestal (controller at layer-2 front, eye height; the
        // standard hatches ride the base), middle 3×5×3 cleanroom-glass fractionating body
        // around a 1×5×1 titanium pipe core with titanium ring beams and four free-standing
        // corner frame columns, top 5×2×5 flared heat cap with grate vents.
        DATA_SCRUBBING_TOWER = HyperCluster.REGISTRATE
                .multiblock("data_scrubbing_tower", DataScrubbingTowerMachine::new)
                .langValue("Data Scrubbing Tower")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.DATA_SCRUBBING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .appearanceBlock(GTBlocks.CASING_STAINLESS_CLEAN)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0..1: the clean-stainless pedestal; 'S' = controller at (2,1,0).
                        .aisle("CCCCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
                        .aisle("CCSCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
                        // y=2..6: glass body around the titanium pipe core ('T'), ring beams
                        // at the section base/top, free-standing corner columns mid-section.
                        .aisle("FFFFF", "FGGGF", "FGTGF", "FGGGF", "FFFFF")
                        .aisle("F###F", "#GGG#", "#GTG#", "#GGG#", "F###F")
                        .aisle("F###F", "#GGG#", "#GTG#", "#GGG#", "F###F")
                        .aisle("F###F", "#GGG#", "#GTG#", "#GGG#", "F###F")
                        .aisle("FFFFF", "FGGGF", "FGTGF", "FGGGF", "FFFFF")
                        // y=7..8: the flared heat cap — grate vents ring the casing core, then flip.
                        .aisle("RRRRR", "REEER", "REEER", "REEER", "RRRRR")
                        .aisle("EEEEE", "ERRRE", "ERRRE", "ERRRE", "EEEEE")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('C', Predicates.blocks(GTBlocks.CASING_STAINLESS_CLEAN.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(
                                        HyperClusterPartAbilities.INFERENCE_COMPUTATION)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('T', Predicates.blocks(GTBlocks.CASING_TITANIUM_PIPE.get()))
                        .where('F', Predicates.frames(GTMaterials.Titanium))
                        .where('G', Predicates.blocks(GTBlocks.CLEANROOM_GLASS.get()))
                        .where('R', Predicates.blocks(GTBlocks.CASING_GRATE.get()))
                        .where('E', Predicates.blocks(GTBlocks.MACHINE_CASING_EV.get()))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu",
                        "block/casings/solid/machine_casing_clean_stainless_steel"),
                        HyperCluster.id("block/machines/data_scrubbing_tower"))
                .register();

        // 0.2.1 (0.5 reshape) — LoRA Engraving Chamber: a wide 7×5×5 gantry optical cleanroom.
        // A white plascrete platform with a filter-casing engraving stage in its centre, large
        // cleanroom-glass front/back windows, and an exposed titanium gantry beam at the top
        // carrying the controller as the suspended engraving column. The plascrete walls host
        // the standard hatches.
        LORA_ENGRAVING_CHAMBER = HyperCluster.REGISTRATE
                .multiblock("lora_engraving_chamber", LoraEngravingChamberMachine::new)
                .langValue("LoRA Engraving Chamber")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.LORA_ENGRAVING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .appearanceBlock(GTBlocks.PLASTCRETE)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the 7×1×5 plascrete platform; 'F' = filter-casing stage at (3,0,2).
                        .aisle("PPPPPPP", "PPPPPPP", "PPPFPPP", "PPPPPPP", "PPPPPPP")
                        // y=1..3: the optical cleanroom — glass front/back, plascrete walls, air core.
                        .aisle("PGGGGGP", "P#####P", "P#####P", "P#####P", "PGGGGGP")
                        .aisle("PGGGGGP", "P#####P", "P#####P", "P#####P", "PGGGGGP")
                        .aisle("PGGGGGP", "P#####P", "P##S##P", "P#####P", "PGGGGGP")
                        // y=4: the exposed titanium gantry — perimeter ring plus central crossbeam.
                        .aisle("TTTTTTT", "T#####T", "TTTTTTT", "T#####T", "TTTTTTT")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('P', Predicates.blocks(GTBlocks.PLASTCRETE.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('F', Predicates.blocks(GTBlocks.FILTER_CASING.get()))
                        .where('G', Predicates.blocks(GTBlocks.CLEANROOM_GLASS.get()))
                        .where('T', Predicates.frames(GTMaterials.Titanium))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu", "block/casings/cleanroom/plascrete"),
                        HyperCluster.id("block/machines/lora_engraving_chamber"))
                .register();

        // 0.2.1 (0.5 reshape) — Red-Team Sandbox: a 7×6×7 octagonal blast dome. Cut corners give
        // the eight-sided outline; the shell is dark solid steel and sturdy HSSE casings with
        // exposed steel-frame collision ribs, 3×2 tempered-glass observation windows on all four
        // faces, one isolated sturdy test pedestal on a hollow interior, and a stepped-in roof.
        RED_TEAM_SANDBOX = HyperCluster.REGISTRATE
                .multiblock("red_team_sandbox", RedTeamSandboxMachine::new)
                .langValue("Red-Team Sandbox")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.RED_TEAM_TESTING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .appearanceBlock(GTBlocks.CASING_STEEL_SOLID)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: octagonal floor of dark solid steel; 'S' = console at (3,0,0).
                        .aisle("#DDSDD#", "DDDDDDD", "DDDDDDD", "DDDDDDD", "DDDDDDD", "DDDDDDD",
                                "#DDDDD#")
                        // y=1: wall base ring; 'P' = the isolated sturdy pedestal at (3,1,3).
                        .aisle("#DDDDD#", "D#####D", "D#####D", "D##P##D", "D#####D", "D#####D",
                                "#DDDDD#")
                        // y=2..3: the 3×2 tempered-glass observation windows with steel-frame ribs.
                        .aisle("#IWWWI#", "I#####I", "W#####W", "W##P##W", "W#####W", "I#####I",
                                "#IWWWI#")
                        .aisle("#IWWWI#", "I#####I", "W#####W", "W#####W", "W#####W", "I#####I",
                                "#IWWWI#")
                        // y=4: the sturdy upper belt; y=5: the stepped-in roof plate.
                        .aisle("#UUUUU#", "U#####U", "U#####U", "U#####U", "U#####U", "U#####U",
                                "#UUUUU#")
                        .aisle("#######", "#DDDDD#", "#DDDDD#", "#DDDDD#", "#DDDDD#", "#DDDDD#",
                                "#######")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('D', Predicates.blocks(GTBlocks.CASING_STEEL_SOLID.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        // The upper belt accepts hatches as optional spots only: per-char ability
                        // predicates each count their OWN branch totals, so minimums may live on
                        // exactly one char ('D' here) or the other branch's validation fails.
                        .where('U', Predicates.blocks(GTBlocks.CASING_HSSE_STURDY.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                        .setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                        .setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMaxGlobalLimited(2)))
                        .where('P', Predicates.blocks(GTBlocks.CASING_HSSE_STURDY.get()))
                        .where('I', Predicates.frames(GTMaterials.Steel))
                        .where('W', Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu",
                        "block/casings/solid/machine_casing_solid_steel"),
                        HyperCluster.id("block/machines/red_team_sandbox"))
                .register();

        // 0.3 — Tier I air-cooled compute rack: a fixed 3×5×2 IV multiblock (intake wall in
        // front, exhaust wall behind) offering up to 24 CWU/t through GTCEu's native computation
        // transmission hatch. No PCB coolant required.
        AIR_COOLED_COMPUTE_RACK = HyperCluster.REGISTRATE
                .multiblock("air_cooled_compute_rack", AirCooledComputeRackMachine::new)
                .langValue("Air-Cooled Compute Rack")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.RACK_CASING_INTAKE)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, UP, BACK)
                        .aisle("III", "III", "ISI", "III", "III")
                        .aisle("EEE", "XXX", "EEE", "EEE", "EEE")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('I', Predicates.blocks(HyperClusterBlocks.RACK_CASING_INTAKE.get())
                                .or(Predicates.abilities(HyperClusterPartAbilities.DATACENTER_HARDWARE)
                                        .setMaxGlobalLimited(1)))
                        .where('E', Predicates.blocks(HyperClusterBlocks.RACK_CASING_EXHAUST.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS).setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS).setMaxGlobalLimited(1)))
                        // The hatch row of the exhaust wall: plain casing, the energy hatch(es),
                        // GTCEu's native computation transmission hatch and the maintenance hatch.
                        .where('X', Predicates.blocks(HyperClusterBlocks.RACK_CASING_EXHAUST.get())
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
                                        .setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/datacenter/rack_casing_front_intake"),
                        HyperCluster.id("block/machines/air_cooled_compute_rack"))
                .register();

        // 0.3 — Tier II precision CRAC: a compact 3×3×1 IV blower unit whose running presence
        // upgrades nearby compute rack rooms to Tier II.
        PRECISION_CRAC = HyperCluster.REGISTRATE
                .multiblock("precision_crac", PrecisionCracMachine::new)
                .langValue("Precision CRAC")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(GTBlocks.MACHINE_CASING_IV)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, UP, BACK)
                        .aisle("CCC", "CSC", "CCC")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('C', Predicates.blocks(GTBlocks.MACHINE_CASING_IV.get())
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu", "block/casings/voltage/iv/side"),
                        HyperCluster.id("block/machines/precision_crac"))
                .register();

        // 0.3 — IV inference coprocessor hatch: an optical computation receiver part with an
        // inference chip slot, attachable to the data scrubbing tower.
        IV_INFERENCE_HATCH = HyperCluster.REGISTRATE
                .machine("iv_inference_hatch", holder -> new IvInferenceHatchMachine(holder))
                .tier(GTValues.IV)
                .langValue("IV Inference Maintenance Hatch")
                .rotationState(RotationState.ALL)
                .abilities(HyperClusterPartAbilities.INFERENCE_COMPUTATION, PartAbility.MAINTENANCE)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE)
                .workableTieredHullModel(HyperCluster.id("block/machines/inference_hatch"))
                .register();

        // 0.4 (0.5 reshape) — the API satellite ground station: a 5×6×5 lattice tower with a
        // 5×5 parabolic dish. The 3×3 satellite-frame base at the bottom carries the
        // controller (front-centre) plus the LV/MV energy and maintenance hatches; above it the
        // satellite-panel dish opens in a stepped concave bowl (5×5 rim, 3×3 ring, bowl bottom)
        // and the feed horn rises two blocks from the bowl bottom — the horn top must see open
        // sky. At most one local fallback gateway part attaches to the frame base.
        API_SATELLITE_STATION = HyperCluster.REGISTRATE
                .multiblock("api_satellite_station", ApiSatelliteStationMachine::new)
                .langValue("API Satellite Station")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.SATELLITE_DISH_FRAME)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: 3×3 hatch platform. Its one-block apron ('c') is air by default and
                        // also accepts an optical pipe, so a physical fiber run can reach a
                        // computation transmission hatch bolted onto the base (0.6.7 混合云光缆).
                        .aisle("ccccc", "cFSFc", "cFFFc", "cFFFc", "ccccc")
                        .aisle("#####", "##T##", "#TTT#", "##T##", "#####")
                        // y=2..4: the reflector opens upward. Four radial arms support its steps.
                        .aisle("#####", "##T##", "#TPT#", "##T##", "#####")
                        .aisle("##T##", "#PPP#", "TPTPT", "#PPP#", "##T##")
                        .aisle("PPPPP", "P###P", "P#H#P", "P###P", "PPPPP")
                        .aisle("#####", "#####", "##H##", "#####", "#####")
                        .where('T', Predicates.blocks(HyperClusterBlocks.SATELLITE_DISH_FRAME.get()))
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('F', Predicates.blocks(HyperClusterBlocks.SATELLITE_DISH_FRAME.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(
                                        HyperClusterPartAbilities.LOCAL_FALLBACK_GATEWAY)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                // 0.6.7 · the physical fiber uplink: a computation transmission
                                // hatch on the frame lets an IV inference hatch at the far end of
                                // an optical cable rent this station's closed-source models.
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('c', Predicates.air()
                                .or(Predicates.blocks(GTBlocks.OPTICAL_PIPES[0].get())))
                        .where('P', Predicates.blocks(HyperClusterBlocks.SATELLITE_DISH_PANEL.get()))
                        .where('H', Predicates.blocks(HyperClusterBlocks.SATELLITE_FEED_HORN.get()))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/cloud/satellite_dish_frame"),
                        HyperCluster.id("block/machines/api_satellite_station"))
                .register();

        // 0.4 — the IV local fallback gateway: a passive part of the satellite station that
        // carries blocked cloud rounds locally (x4 duration, EU instead of Tokens).
        LOCAL_FALLBACK_GATEWAY = HyperCluster.REGISTRATE
                .machine("local_fallback_gateway", holder -> new LocalFallbackGatewayMachine(holder))
                .tier(GTValues.IV)
                .langValue("Local Fallback Gateway")
                .rotationState(RotationState.ALL)
                .abilities(HyperClusterPartAbilities.LOCAL_FALLBACK_GATEWAY)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE)
                .workableTieredHullModel(HyperCluster.id("block/machines/local_fallback_gateway"))
                .register();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6 — LuV smart compute and training //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void initLuvMachines() {
        HyperCluster.REGISTRATE.addRawLang("hypercluster.tensor_training", "Tensor Pretraining");

        // Tooltips and UI keys for the four 0.6 machines.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.tooltip",
                "Tier III cold-plate liquid rack: 4 LuV liquid blades give up to 64 CWU/t through optical pipes. Drinks distilled water or PCB coolant; PUE 1.20.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.label.blades",
                "Liquid blades");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.label.snack", "Snack");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.blade_slot",
                "LuV liquid blade slot: 16 CWU/t per blade. Memory lives elsewhere — build a VRAM Storage Rack.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.snack_slot",
                "Green snack pack: keep the machine room tidy (-5% total EU/t, config-gated).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.providing",
                "Providing computation");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.computation",
                "Computation: %s / %s CWU/t");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.bandwidth",
                "Switch bandwidth: up to %s CWU/t per tick");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.room",
                "Room rating: Tier %s (environment %s)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.pue",
                "PUE: %s (IT %s EU/t + cooling %s EU/t)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.standby",
                "Standby: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.coolant",
                "Cold-plate coolant: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.coolant.none",
                "DRY — no cold-plate coolant");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.snack_bonus",
                "Snack pack bonus active: -5% total EU/t.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.none",
                "Providing computation.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.paused",
                "Derated to 0 CWU/t: rack paused (soft mallet).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.maintenance",
                "Derated to 0 CWU/t: maintenance problems unfixed.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.no_blades",
                "Derated to 0 CWU/t: no liquid blades inserted.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.low_power",
                "Derated to 0 CWU/t: not enough energy.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.liquid_cooled_compute_rack.derate.no_coolant",
                "Derated to 0 CWU/t: cold plates starved of coolant.");

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ups_power_array.tooltip",
                "UPS power distribution array: float-charges while the grid is up and covers a nearby pretraining cluster for 60 s of brownout.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ups_power_array.discharging", "On backup power");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ups_power_array.charge",
                "Battery charge: %s (%s EU)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ups_power_array.cover",
                "Remaining cover: %s / %s");

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.tooltip",
                "Tensor pretraining cluster: long LuV runs over high-purity datasets with NBT checkpoints, a VRAM (OOM) gate and UPS-protected resume.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.training",
                "Training");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.progress",
                "Progress: %s (checkpoint %s%%)");
        // 0.6.6: the VRAM lines report what the machine really reserved vs. what the room has free.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.vram",
                "VRAM: job needs %s TB / reserved %s TB");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.vram_free",
                "VRAM pool free for this cluster: %s TB");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.ups",
                "UPS cover: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.ups.covered",
                "covered");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.ups.bare",
                "none — unsaved progress is at risk");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.backup",
                "Running on UPS backup power — the checkpoint survives this brownout.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.idle", "");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.no_dataset",
                "Feed a high-purity dataset into the item import bus to start a run.");
        // 0.6.5 — the circuit picks the trained model; an unknown circuit number refuses to start.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.model",
                "Training model: %s (circuit #1–#5 selects the open model)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.no_model",
                "Unknown model circuit: use programmed circuits #1–#5 to pick the open model to train.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.output_blocked",
                "Training complete: extract an item from the export bus to release the module.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.no_computation",
                "No connected CWU/t: check the raised floor or the optical pipe.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.oom",
                "OOM: connected racks do not provide enough VRAM to start this job.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.no_coolant",
                "No distilled water or PCB coolant in the fluid hatches.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.low_power",
                "Not enough LuV power, or the maintenance hatch has open problems.");
        HyperCluster.REGISTRATE.addRawLang(
                "hypercluster.machine.tensor_pretraining_cluster.state.no_power_checkpoint_lost",
                "Run stopped: power or cooling lost. Progress rolled back to the last checkpoint.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.state.paused",
                "Paused (soft mallet).");
        // 0.6.8 — the domain-mix window, GRPO self-play and synthetic feedstock lines.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.domains",
                "Domain window: %s distinct · head streak %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.grpo",
                "GRPO self-play rounds completed: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.feed.synthetic",
                "Feeding distilled synthetic data: runs at double speed, weights stay clean.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.tensor_pretraining_cluster.feed.watermarked",
                "Feeding WATERMARKED synthetic data: double speed, but the weights come out contaminated!");
        HyperCluster.REGISTRATE.addRawLang(
                "hypercluster.machine.tensor_pretraining_cluster.state.grpo_capped",
                "GRPO cap reached: this module is already fully self-played (level 3).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.training.domain.mining", "Mining");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.training.domain.chemical", "Chemical");

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.tooltip",
                "Cloud offload node: rents the host liquid rack's spare CWU/t and pays the bound player's cloud account Tokens at the room's PUE rate.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.label.credential",
                "API credential");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.credential_slot",
                "API credential card: the cloud account that receives the rental Tokens.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.renting",
                "Rented out: %s CWU/t");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.payout",
                "Last payout: %s Tokens");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.lifetime",
                "Lifetime payout: %s Tokens");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.renting",
                "Renting spare computation.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.no_credential",
                "Insert a bound API credential card.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.no_host",
                "Not attached to a liquid-cooled compute rack.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.no_link",
                "No computation reception hatch on this frame.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.no_computation",
                "The host rack has no spare CWU/t this tick.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.unformed",
                "The structure is not formed.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.unloaded",
                "Unloaded.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.cloud_offload_node.reason.detached",
                "Detached from its host.");

        // ---- Tier III cold-plate liquid rack: 5×5×3 double-row cabinet ----
        // start(RIGHT, BACK, UP) => char index walks east (+x), aisle index walks south (+z),
        // string index walks up (+y). Each .aisle(...) is ONE y layer holding 3 aisles of 5 chars:
        // 5 wide (x) × 3 deep (z) × 5 tall (y). The controller 'S' sits at x=2, z=0 of layer y=2
        // — the front face, second layer, i.e. eye height for a standing player.
        LIQUID_COOLED_COMPUTE_RACK = HyperCluster.REGISTRATE
                .multiblock("liquid_cooled_compute_rack", LiquidCooledComputeRackMachine::new)
                .langValue("Liquid-Cooled Compute Rack")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.LIQUID_RACK_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the closed plinth (the whole 5×3 footprint is solid casing).
                        .aisle("LLLLL", "LLLLL", "LLLLL")
                        // y=1: intake row — perforated glass doors front, catwalk behind.
                        .aisle("LGGGL", "LGGGL", "LLLLL")
                        // y=2: the blade bay — controller front, cold-plate spine at the back.
                        .aisle("LGCSL", "L###L", "LCCCL")
                        // y=3: exhaust row — glass doors again.
                        .aisle("LGGGL", "LGGGL", "LLLLL")
                        // y=4: the overhead cable tray (girders on the rim, grates in the middle,
                        // and one dedicated cell for the optional cloud offload node).
                        .aisle("TTTTT", "T###T", "THHHT")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('L', Predicates.blocks(HyperClusterBlocks.LIQUID_RACK_CASING.get())
                                .or(Predicates.abilities(HyperClusterPartAbilities.DATACENTER_HARDWARE)
                                        .setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                // The optional cloud offload node rides any casing cell of the
                                // cabinet wall; at most one per rack.
                                .or(Predicates.abilities(HyperClusterPartAbilities.CLOUD_OFFLOAD)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('G', Predicates.blocks(GTBlocks.CASING_LAMINATED_GLASS.get()))
                        .where('C', Predicates.blocks(GTBlocks.COMPUTER_CASING.get())
                                .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS).setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(HyperClusterPartAbilities.CLOUD_OFFLOAD)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1)))
                        .where('T', Predicates.frames(GTMaterials.TungstenSteel))
                        .where('H', Predicates.blocks(GTBlocks.CASING_GRATE.get()))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/datacenter/liquid_rack_casing"),
                        HyperCluster.id("block/machines/liquid_cooled_compute_rack"))
                .register();

        // ---- UPS power distribution array: 5×4×3 industrial battery bank ----
        // 5 wide (x) × 3 deep (z) × 4 tall (y); controller at x=2, z=0 of layer y=1.
        UPS_POWER_ARRAY = HyperCluster.REGISTRATE
                .multiblock("ups_power_array", UpsPowerArrayMachine::new)
                .langValue("UPS Power Array")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.UPS_BATTERY_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the battery racks on the plinth.
                        .aisle("UUUUU", "UUUUU", "UUUUU")
                        // y=1: the console row — controller front, cell banks behind.
                        .aisle("UUSUU", "UUUUU", "UUUUU")
                        // y=2: the open bus-bar walkway between the two banks.
                        .aisle("U###U", "#FFF#", "U###U")
                        // y=3: the overhead steel girder ring carrying the cable tray.
                        .aisle("TTTTT", "T###T", "TTTTT")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('U', Predicates.blocks(HyperClusterBlocks.UPS_BATTERY_CASING.get())
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('F', Predicates.blocks(GTBlocks.CASING_STEEL_SOLID.get()))
                        .where('T', Predicates.frames(GTMaterials.Steel))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/datacenter/ups_battery_casing"),
                        HyperCluster.id("block/machines/ups_power_array"))
                .register();

        // ---- Tensor pretraining cluster: 7×6×7 stepped cluster ----
        // 7 wide (x) × 7 deep (z) × 6 tall (y); controller at x=2, z=0 of layer y=1 (2nd layer,
        // front face = comfortable eye height).
        TENSOR_PRETRAINING_CLUSTER = HyperCluster.REGISTRATE
                .multiblock("tensor_pretraining_cluster", TensorPretrainingClusterMachine::new)
                .langValue("Tensor Pretraining Cluster")
                .recipeType(HyperClusterRecipeTypes.TENSOR_TRAINING_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .rotationState(RotationState.NON_Y_AXIS)
                .appearanceBlock(GTBlocks.COMPUTER_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the heavy casing base.
                        .aisle("BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB")
                        // y=1: the base shoulder; controller on the front face.
                        .aisle("BBSBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB")
                        // y=2..3: the waisted glass core section, inset one ring on all sides.
                        .aisle("#######", "#GGGGG#", "#GCGCG#", "#GGGGG#", "#GCGCG#", "#GGGGG#", "#######")
                        .aisle("#######", "#GGGGG#", "#GCGCG#", "#GGGGG#", "#GCGCG#", "#GGGGG#", "#######")
                        // y=4: the re-widened shoulder.
                        .aisle("BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB", "BBBBBBB")
                        // y=5: the heat-dissipation ring beam on the roof rim.
                        .aisle("TTTTTTT", "T#####T", "T#####T", "T#####T", "T#####T", "T#####T", "TTTTTTT")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('B', Predicates.blocks(GTBlocks.COMPUTER_CASING.get())
                                .or(Predicates.abilities(PartAbility.IMPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_ITEMS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_RECEPTION)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('G', Predicates.blocks(GTBlocks.CLEANROOM_GLASS.get()))
                        .where('C', Predicates.blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get()))
                        .where('T', Predicates.frames(GTMaterials.TungstenSteel))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu", "block/casings/hpca/computer_casing/side"),
                        HyperCluster.id("block/machines/tensor_pretraining_cluster"))
                .register();

        // ---- Cloud compute offload node: LuV optical part on the liquid rack ----
        CLOUD_OFFLOAD_NODE = HyperCluster.REGISTRATE
                .machine("cloud_offload_node", CloudOffloadNodeMachine::new)
                .tier(GTValues.LuV)
                .langValue("Cloud Offload Node")
                .rotationState(RotationState.ALL)
                .abilities(HyperClusterPartAbilities.CLOUD_OFFLOAD)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE)
                .workableTieredHullModel(HyperCluster.id("block/machines/cloud_offload_node"))
                .register();

        // ---- Context compressor: 3×3×3 compact LuV squeeze box ----
        // 3 wide (x) × 3 deep (z) × 3 tall (y); controller front-centre, second layer.
        // A plain recipe machine: hot KV Cache in, compressed KV Cache out, CWU/t through the
        // computation reception hatch, exactly GTCEu's research-station contract.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.context_compression", "Context Compression");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.context_compressor.tooltip",
                "Context compressor (LuV): squeezes hot KV Cache thermal fluid from a busy MoE router back into compressed KV Cache — premium cold-plate fill for the racks, and the router's fast cold-start reserve. Drinks CWU/t and LuV power.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.context_compressor.working", "Compressing");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.context_compressor.ratio",
                "Compression ratio: %s mB hot fluid → %s mB compressed");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.context_compressor.cwu",
                "Compression compute cost: %s CWU/t");
        CONTEXT_COMPRESSOR = HyperCluster.REGISTRATE
                .multiblock("context_compressor", ContextCompressorMachine::new)
                .langValue("Context Compressor")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(HyperClusterRecipeTypes.CONTEXT_COMPRESSION_RECIPES)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .appearanceBlock(GTBlocks.MACHINE_CASING_LuV)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        .aisle("CCC", "CCC", "CCC")
                        .aisle("CSC", "CCC", "CCC")
                        .aisle("CCC", "CCC", "CCC")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('C', Predicates.blocks(GTBlocks.MACHINE_CASING_LuV.get())
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(1))
                                // The CWU/t the squeeze drinks rides the reception hatch.
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_RECEPTION)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(new ResourceLocation("gtceu",
                        "block/casings/voltage/luv/side"),
                        HyperCluster.id("block/machines/context_compressor"))
                .register();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.1 — machine-room topology completion, TB memory and model deployment //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static void initTopologyMachines() {
        DATACENTER_HARDWARE_HATCH = HyperCluster.REGISTRATE
                .machine("datacenter_hardware_hatch", DatacenterHardwareHatchMachine::new)
                .tier(GTValues.IV)
                .langValue("Datacenter Hardware Hatch")
                .rotationState(RotationState.ALL)
                .abilities(HyperClusterPartAbilities.DATACENTER_HARDWARE)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .workableTieredHullModel(HyperCluster.id("block/machines/inference_hatch"))
                .register();

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.datacenter_hardware_hatch.tooltip",
                "Access the attached rack's installed hardware from the hatch face.");

        // ---- lang: TB memory items, the three new machines and the model catalog ----
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.tooltip",
                "TB-scale cluster memory cabinet: four HBM modules expose the cluster VRAM pool (16 TB with IV modules, 64 TB with LuV).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.module_slot",
                "HBM module slot: IV gives 4 TB, LuV gives 16 TB. Four modules fill the rack.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.online",
                "Memory online");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.pool",
                "Cluster memory pool: %s TB (rack maximum %s TB)");
        // 0.6.6: used / free, i.e. what consumers really booked vs. what is left to reserve.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.usage",
                "Reserved: %s TB / Free: %s TB");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.draw",
                "Module refresh draw: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.state.online", "");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.state.empty",
                "No HBM modules inserted.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.state.maintenance",
                "Memory offline: maintenance problems unfixed.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.state.paused",
                "Memory offline: rack paused (soft mallet).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.vram_storage_rack.state.low_power",
                "Memory offline: not enough energy to refresh the modules.");

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.tooltip",
                "Optical fabric switch: aggregates rack resources over compliant raised floors and native optical links.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.serving",
                "Serving the cluster");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.members",
                "Member racks: %s (%s CWU/t aggregated)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.bandwidth",
                "Switch bandwidth ceiling: %s CWU/t");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.memory",
                "Aggregated cluster memory: %s TB");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.busy",
                "503 Server Busy: over the bandwidth ceiling, cooling down (%ss).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.no_members",
                "No connected computation providers.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.busy_503",
                "503 Server Busy: over the bandwidth ceiling.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.low_power",
                "Not enough energy.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.paused",
                "Paused (soft mallet).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.maintenance",
                "Maintenance problems unfixed.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.optical_fabric_switch.status.serving", "");

        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.tooltip",
                "MoE routing rack: deploys open-weight models into the cluster memory pool, with four LoRA slots and the DeepThink charge switch.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.model_slot",
                "Deployment slot: one open-weight module. The model loads into cluster memory.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.lora_slot",
                "LoRA extension slot: mining or chemical LoRA card, +4 TB and +4 CWU/t each.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.deepthink.tooltip",
                "DeepThink: reserve 16 TB for supported models.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.online",
                "Model online");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.model_line",
                "Deployed model: %s");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.vram",
                "VRAM: %s TB reserved / %s TB free in the pool");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.compute",
                "Compute: %s CWU/t billed / %s CWU/t available");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.deepthink.on",
                "DeepThink charged: by-products forced to 100%.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.online", "");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.empty",
                "Insert an open-weight module to deploy a model.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.loading",
                "Waiting for enough cluster compute to load the model.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.oom",
                "OOM: the cluster memory pool is too small for this model.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.evicted",
                "Model evicted: the memory pool or compute feed went away.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.paused",
                "Paused (soft mallet).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.state.maintenance",
                "Maintenance problems unfixed.");
        // 0.6.8 — the KV Cache exhaust and the deployed weights' quality flags.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.kv",
                "KV Cache exhaust: %s mB/t (lifetime %s mB)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.watermark",
                "ALERT: provider watermark in the deployed weights — weaker by-product bonus.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.overfit",
                "Overfit level %s: weaker by-product bonus.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.balanced",
                "Balanced domain mix: stronger by-product bonus.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.moe_router_rack.grpo",
                "GRPO self-play level %s: higher by-product chance and EU/t discount.");

        // ---- model catalog display names ----
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.qwen_9187_pro_max_ultra",
                "Qwen 9187 Pro-Max-Ultra");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.deepseek_v6767_flash",
                "DeepSeek-V6767 Flash");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.deepseek_v6767_pro",
                "DeepSeek-V6767 Pro");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.glm_2333_flash", "GLM-2333 Flash");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.glm_2333_max", "GLM-2333 Max");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.gemini_titanium_4_0", "Gemini-Titanium-4.0");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.gemini_platinum", "Gemini-Platinum");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.gemini_xenon", "Gemini-Xenon");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.gpt_1145_multiverse", "GPT-1145 Multiverse");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.grok_420", "Grok-420");

        // ---- VRAM storage rack: 5×5×3, the memory cabinet ----
        // start(RIGHT, BACK, UP): char->east(+x), aisle->south(+z), string->up(+y).
        // Controller on the front face, second layer: x=2, y=1, z=0.
        VRAM_STORAGE_RACK = HyperCluster.REGISTRATE
                .multiblock("vram_storage_rack", VramStorageRackMachine::new)
                .langValue("VRAM Storage Rack")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.VRAM_RACK_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the closed plinth.
                        .aisle("VVVVV", "VVVVV", "VVVVV")
                        // y=1: the module bays behind glass doors; controller front-centre.
                        .aisle("VGGGV", "V###V", "VGGGV")
                        // y=2: the module bay row with the memory spine at the back.
                        .aisle("VGVSV", "V###V", "VMMMV")
                        // y=3: the upper bay row.
                        .aisle("VGGGV", "V###V", "VGGGV")
                        // y=4: the steel cable tray roof.
                        .aisle("TTTTT", "T###T", "TTTTT")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('V', Predicates.blocks(HyperClusterBlocks.VRAM_RACK_CASING.get())
                                .or(Predicates.abilities(HyperClusterPartAbilities.DATACENTER_HARDWARE)
                                        .setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('G', Predicates.blocks(GTBlocks.CASING_LAMINATED_GLASS.get()))
                        .where('M', Predicates.blocks(GTBlocks.COMPUTER_CASING.get()))
                        .where('T', Predicates.frames(GTMaterials.TungstenSteel))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/datacenter/vram_rack_casing"),
                        HyperCluster.id("block/machines/vram_storage_rack"))
                .register();

        // ---- Optical fabric switch: 5×4×3 backplane cabinet ----
        // Controller front-centre, second layer: x=2, y=1, z=0.
        OPTICAL_FABRIC_SWITCH = HyperCluster.REGISTRATE
                .multiblock("optical_fabric_switch", OpticalFabricSwitchMachine::new)
                .langValue("Optical Fabric Switch")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(HyperClusterBlocks.OPTICAL_SWITCH_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the heavy backplane plinth.
                        .aisle("OOOOO", "OOOOO", "OOOOO")
                        // y=1: the port row; controller front-centre.
                        .aisle("OOOSO", "OOOOO", "OOOOO")
                        // y=2: the exposed fibre tray behind a glass front.
                        .aisle("OGGGO", "O###O", "O###O")
                        // y=3: the overhead steel frame carrying the fibre bridge.
                        .aisle("TTTTT", "T###T", "T###T")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('O', Predicates.blocks(HyperClusterBlocks.OPTICAL_SWITCH_CASING.get())
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_RECEPTION)
                                        .setMaxGlobalLimited(4))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
                                        .setMaxGlobalLimited(4))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('G', Predicates.blocks(GTBlocks.CASING_LAMINATED_GLASS.get()))
                        .where('T', Predicates.frames(GTMaterials.Steel))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                .workableCasingModel(HyperCluster.id("block/datacenter/optical_switch_casing"),
                        HyperCluster.id("block/machines/optical_fabric_switch"))
                .register();

        // ---- MoE routing rack: 5×5×5 stepped control cluster ----
        // Controller front-centre on the second layer: x=2, y=1, z=0.
        MOE_ROUTER_RACK = HyperCluster.REGISTRATE
                .multiblock("moe_router_rack", MoeRouterRackMachine::new)
                .langValue("MoE Routing Rack")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(GTBlocks.COMPUTER_CASING)
                .pattern(definition -> FactoryBlockPattern.start(RIGHT, BACK, UP)
                        // y=0: the heavy base plate.
                        .aisle("CCCCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
                        // y=1: the deployment console row (controller front-centre).
                        .aisle("CCSCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
                        // y=2: the routing core, glass around the compute spine.
                        .aisle("CGGGC", "G###G", "G#R#G", "G###G", "CGGGC")
                        // y=3: the re-widened shoulder.
                        .aisle("CCCCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
                        // y=4: the stepped-in roof with the heat ring beam.
                        .aisle("#####", "#TTT#", "#TTT#", "#TTT#", "#####")
                        .where('S', Predicates.controller(Predicates.blocks(definition.getBlock())))
                        .where('C', Predicates.blocks(GTBlocks.COMPUTER_CASING.get())
                                .or(Predicates.abilities(HyperClusterPartAbilities.DATACENTER_HARDWARE)
                                        .setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.INPUT_ENERGY)
                                        .setMinGlobalLimited(1).setMaxGlobalLimited(2))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_RECEPTION)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
                                        .setMaxGlobalLimited(1))
                                // 0.6.8: optional fluid hatches — the KV Cache exhaust export and
                                // the compressed-KV cold-start reserve import. Min 0 keeps every
                                // pre-0.6.8 structure forming unchanged.
                                .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)
                                        .setMinGlobalLimited(0).setMaxGlobalLimited(1))
                                .or(Predicates.autoAbilities(true, false, false)))
                        .where('G', Predicates.blocks(GTBlocks.CLEANROOM_GLASS.get()))
                        .where('R', Predicates.blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get()))
                        .where('T', Predicates.frames(GTMaterials.TungstenSteel))
                        .where('#', Predicates.air())
                        .build())
                .allowExtendedFacing(false)
                // 0.6.3: attach the floating 6×6 whale-maid display. The 5×5×5 pattern above is
                // untouched — the screen is a pure client-side quad, so TopologyTests and saved
                // worlds are unaffected.
                // workableCasingModel() also declares the RECIPE_LOGIC_STATUS property; using
                // .model(...) directly means declaring it here, or the blockstate has no such
                // property and data generation fails.
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE)
                .model(GTMachineModels.createWorkableCasingMachineModel(
                        new ResourceLocation("gtceu", "block/casings/hpca/computer_casing/side"),
                        HyperCluster.id("block/machines/moe_router_rack"))
                        .andThen(b -> b.addDynamicRenderer(MoeScreenRender::new)))
                .register();
    }

    /** Mirrors GTMachines.init(): GTCEu 7.4.0 registers render states of its own machines only. */
    /**
     * 0.6.6 — the four single-block telemetry hosts of the metallurgy and assembly chains. They
     * share one machine class ({@link DomainTelemetryMachine}) and one recipe type per domain.
     */
    private static void initIndustryTelemetryMachines() {
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ev_telemetry_arc_furnace.tooltip",
                "Settles metallurgy telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed, double the tempered glass).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.ev_telemetry_assembler.tooltip",
                "Settles assembly telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed, half the fluid pipes).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_telemetry_circuit_assembler.tooltip",
                "Settles assembly telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed, half the resistors).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.machine.iv_telemetry_laser_engraver.tooltip",
                "Settles assembly telemetry against real outputs. Base recipe: circuit #1. Chip recipe: circuit #2 (chip is not consumed, half the engraving time).");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_metallurgy", "Telemetry Metallurgy");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.telemetry_assembly", "Telemetry Assembly");

        EV_TELEMETRY_ARC_FURNACE = telemetryMachine("ev_telemetry_arc_furnace", "EV Telemetry Arc Furnace",
                TelemetryDomain.METALLURGY, GTValues.EV, HyperClusterRecipeTypes.TELEMETRY_METALLURGY_RECIPES);
        EV_TELEMETRY_ASSEMBLER = telemetryMachine("ev_telemetry_assembler", "EV Telemetry Assembler",
                TelemetryDomain.ASSEMBLY, GTValues.EV, HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES);
        IV_TELEMETRY_CIRCUIT_ASSEMBLER = telemetryMachine("iv_telemetry_circuit_assembler",
                "IV Telemetry Circuit Assembler", TelemetryDomain.ASSEMBLY, GTValues.IV,
                HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES);
        IV_TELEMETRY_LASER_ENGRAVER = telemetryMachine("iv_telemetry_laser_engraver",
                "IV Telemetry Laser Engraver", TelemetryDomain.ASSEMBLY, GTValues.IV,
                HyperClusterRecipeTypes.TELEMETRY_ASSEMBLY_RECIPES);
    }

    /** One telemetry demonstrator: the tiered template plus the log buffer, on a shared recipe type. */
    private static MachineDefinition telemetryMachine(String name, String englishName, TelemetryDomain domain,
                                                      int tier, GTRecipeType type) {
        return HyperCluster.REGISTRATE
                .machine(name, holder -> new DomainTelemetryMachine(holder, domain, tier))
                .tier(tier)
                .langValue(englishName)
                .editableUI(TelemetryMachine.telemetryEditableUi(name).apply(HyperCluster.id(name), type))
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(type)
                .recipeModifier(GTRecipeModifiers.OC_NON_PERFECT)
                .workableTieredHullModel(HyperCluster.id("block/machines/" + name))
                .tooltips(GTMachineUtils.workableTiered(tier, GTValues.V[tier], GTValues.V[tier] * 64L, type,
                        defaultTankSizeFunction.applyAsInt(tier), true))
                .register();
    }

    private static void registerRenderStates() {
        // Addon machines register after GTMachines.init(), so their MachineRenderStates never
        // enter MachineDefinition.RENDER_STATE_REGISTRY — the render-state sync payload then
        // fails ("Can't find id ... in IdMapper") and clients never see recipe_logic_status
        // switch, leaving the front overlay on its idle texture. Register them explicitly
        // (every machine added to this addon MUST be listed here — asserted by SurvivalCraftingTests).
        for (MachineDefinition machine : new MachineDefinition[] { HV_MICRO_BURNER, HV_TELEMETRY_ORE_WASHER,
                HV_TELEMETRY_HATCH,
                EV_TELEMETRY_CHEMICAL_REACTOR, DATA_SCRUBBING_TOWER, LORA_ENGRAVING_CHAMBER,
                RED_TEAM_SANDBOX, AIR_COOLED_COMPUTE_RACK, PRECISION_CRAC, IV_INFERENCE_HATCH,
                API_SATELLITE_STATION, LOCAL_FALLBACK_GATEWAY,
                LIQUID_COOLED_COMPUTE_RACK, UPS_POWER_ARRAY, TENSOR_PRETRAINING_CLUSTER,
                CLOUD_OFFLOAD_NODE,
                VRAM_STORAGE_RACK, OPTICAL_FABRIC_SWITCH, MOE_ROUTER_RACK, DATACENTER_HARDWARE_HATCH,
                CONTEXT_COMPRESSOR,
                EV_TELEMETRY_ARC_FURNACE, EV_TELEMETRY_ASSEMBLER, IV_TELEMETRY_CIRCUIT_ASSEMBLER,
                IV_TELEMETRY_LASER_ENGRAVER }) {
            for (com.gregtechceu.gtceu.client.model.machine.MachineRenderState renderState : machine
                    .getStateDefinition().getPossibleStates()) {
                MachineDefinition.RENDER_STATE_REGISTRY.add(renderState);
            }
        }
    }
}
