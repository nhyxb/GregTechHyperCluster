package dev.hypercluster.common.item;

import net.minecraft.network.chat.MutableComponent;

import com.tterrag.registrate.util.entry.ItemEntry;
import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.TelemetryDomain;

import java.util.function.Function;

import javax.annotation.Nullable;

/**
 * All items of GregTech HyperCluster.
 *
 * <p>
 * The telemetry-chain items are plain, stackable (64) items with one translatable tooltip line
 * each: they are the identity anchors of the 0.1 release (P01) and the 0.2 data workshop.
 *
 * <p>
 * <b>0.6.6.</b> The chain now spans four domains ({@link TelemetryDomain}). Its high-purity
 * datasets are {@link HighPurityDatasetItem}s (they may carry a poisoned-sample flag) and its LoRA
 * cards are {@link LoraCardItem}s (family, rank, covered domains, backdoor).
 */
public final class HyperClusterItems {

    // 0.1 — mining telemetry chain.
    public static final ItemEntry<TooltipItem> MINING_TELEMETRY_LOG = register("mining_telemetry_log",
            "Mining Telemetry Log", "Recorded by an ore-processing machine when a tracked recipe batch settles.");
    public static final ItemEntry<TooltipItem> BLANK_CARRIER = register("blank_carrier",
            "Blank Carrier", "Read-only carrier used to burn telemetry logs into an edge chip.");
    public static final ItemEntry<TooltipItem> MINING_EDGE_CHIP = register("mining_edge_chip",
            "Mining Edge Chip", "Edge-inference chip burned from telemetry. Unlocks enhanced ore-processing recipes.");

    // 0.2 — chemical telemetry + data workshop chain.
    public static final ItemEntry<TooltipItem> CHEMICAL_TELEMETRY_LOG = register("chemical_telemetry_log",
            "Chemical Telemetry Log",
            "Recorded by a chemical machine when a tracked recipe batch settles. Scrub it in the data tower.");
    public static final ItemEntry<TooltipItem> CLEAN_DATASET = register("clean_dataset",
            "Clean Dataset", "Interference-free residue of telemetry scrubbing. Formats blank carriers.");
    public static final ItemEntry<HighPurityDatasetItem> HIGH_PURITY_MINING_DATASET = registerDataset(
            "high_purity_mining_dataset",
            "High-Purity Mining Dataset", "Domain dataset refined from mining telemetry. Burns mining chips fast.");
    public static final ItemEntry<HighPurityDatasetItem> HIGH_PURITY_CHEMICAL_DATASET = registerDataset(
            "high_purity_chemical_dataset",
            "High-Purity Chemical Dataset", "Domain dataset refined from chemical telemetry. Burns chemical chips.");
    public static final ItemEntry<TooltipItem> CORRUPTED_NOISE = register("corrupted_noise",
            "Corrupted Noise", "Unreadable telemetry garbage. Recycle it in the data tower for raw silicon.");
    public static final ItemEntry<TooltipItem> CHEMICAL_EDGE_CHIP = register("chemical_edge_chip",
            "Chemical Edge Chip", "Edge-inference chip for the chemical domain. Unlocks reagent-saving recipes.");

    // 0.2.1 — fine-tuning (LoRA) + red-team alignment chain.
    public static final ItemEntry<TooltipItem> GOLDEN_DATASET = register("golden_dataset",
            "Golden Dataset", "Golden-labelled samples exhaled by the scrubbing tower. Perfect engraving grade.");
    public static final ItemEntry<LoraCardItem> MINING_LORA_CARD = registerLora("mining_lora_card",
            TelemetryDomain.MINING,
            "Mining LoRA Card", "Domain fine-tune card engraved from high-purity mining data. Circuit #3 recipes.");
    public static final ItemEntry<LoraCardItem> CHEMICAL_LORA_CARD = registerLora("chemical_lora_card",
            TelemetryDomain.CHEMICAL,
            "Chemical LoRA Card",
            "Domain fine-tune card engraved from high-purity chemical data. Circuit #3 recipes.");
    public static final ItemEntry<TooltipItem> ALIGNED_MINING_EDGE_CHIP = register("aligned_mining_edge_chip",
            "Aligned Mining Edge Chip",
            "Passed red-team adversarial validation. Stable circuit #4 mining recipes at 25% less energy.");
    public static final ItemEntry<TooltipItem> ALIGNED_CHEMICAL_EDGE_CHIP = register(
            "aligned_chemical_edge_chip",
            "Aligned Chemical Edge Chip",
            "Passed red-team adversarial validation. Stable circuit #4 chemical recipes at 25% less energy.");

    // 0.6.6 — metallurgy telemetry chain (EBF / alloy blast smelter / vacuum freezer / arc furnace).
    public static final ItemEntry<TooltipItem> METALLURGY_TELEMETRY_LOG = register("metallurgy_telemetry_log",
            "Metallurgy Telemetry Log",
            "Recorded by a smelting or freezing machine when a tracked recipe batch settles. Scrub it in the data tower.");
    public static final ItemEntry<HighPurityDatasetItem> HIGH_PURITY_METALLURGY_DATASET = registerDataset(
            "high_purity_metallurgy_dataset",
            "High-Purity Metallurgy Dataset",
            "Domain dataset refined from metallurgy telemetry. Burns metallurgy chips fast.");
    public static final ItemEntry<TooltipItem> METALLURGY_EDGE_CHIP = register("metallurgy_edge_chip",
            "Metallurgy Edge Chip", "Edge-inference chip for the metallurgy domain. Unlocks yield-boosting recipes.");
    public static final ItemEntry<TooltipItem> ALIGNED_METALLURGY_EDGE_CHIP = register(
            "aligned_metallurgy_edge_chip",
            "Aligned Metallurgy Edge Chip",
            "Passed red-team adversarial validation. Stable circuit #4 metallurgy recipes at 25% less energy.");
    public static final ItemEntry<LoraCardItem> METALLURGY_LORA_CARD = registerLora("metallurgy_lora_card",
            TelemetryDomain.METALLURGY,
            "Metallurgy LoRA Card",
            "Domain fine-tune card engraved from high-purity metallurgy data. Circuit #3 recipes.");

    // 0.6.6 — assembly telemetry chain (assembler / circuit assembler / assembly line / laser engraver).
    public static final ItemEntry<TooltipItem> ASSEMBLY_TELEMETRY_LOG = register("assembly_telemetry_log",
            "Assembly Telemetry Log",
            "Recorded by an assembling or engraving machine when a tracked recipe batch settles. Scrub it in the data tower.");
    public static final ItemEntry<HighPurityDatasetItem> HIGH_PURITY_ASSEMBLY_DATASET = registerDataset(
            "high_purity_assembly_dataset",
            "High-Purity Assembly Dataset",
            "Domain dataset refined from assembly telemetry. Burns assembly chips fast.");
    public static final ItemEntry<TooltipItem> ASSEMBLY_EDGE_CHIP = register("assembly_edge_chip",
            "Assembly Edge Chip", "Edge-inference chip for the assembly domain. Unlocks part-saving recipes.");
    public static final ItemEntry<TooltipItem> ALIGNED_ASSEMBLY_EDGE_CHIP = register("aligned_assembly_edge_chip",
            "Aligned Assembly Edge Chip",
            "Passed red-team adversarial validation. Stable circuit #4 assembly recipes at 25% less energy.");
    public static final ItemEntry<LoraCardItem> ASSEMBLY_LORA_CARD = registerLora("assembly_lora_card",
            TelemetryDomain.ASSEMBLY,
            "Assembly LoRA Card",
            "Domain fine-tune card engraved from high-purity assembly data. Circuit #3 recipes.");

    // 0.6.6 — the merged LoRA card: two same-family cards in one slot, discounted bonus.
    public static final ItemEntry<LoraCardItem> MERGED_LORA_CARD = registerLora("merged_lora_card", null,
            "Merged LoRA Card",
            "Two same-family LoRA cards fused into one: covers every listed domain at a discount, for one slot and less VRAM.");

    // 0.6.6 — jailbreak-mining intel, sold at a satellite station.
    public static final ItemEntry<TooltipItem> CLOSED_SOURCE_CLUE = register("closed_source_clue",
            "Closed-Source Clue",
            "A lead stripped out of a closed-source model by adversarial mining. Satellite stations pay well for it.");
    public static final ItemEntry<TooltipItem> JAILBREAK_FRAGMENT = register("jailbreak_fragment",
            "Jailbreak Fragment",
            "A rare fragment of raw reasoning pried loose from a closed-source model. Worth a fortune at a satellite station.");

    // 0.6.8 — closed-source distillation: watermarked synthetic data and the scrubbed variant.
    public static final ItemEntry<SyntheticDatasetItem> WATERMARKED_SYNTHETIC_DATASET = registerSynthetic(
            "watermarked_synthetic_dataset", "Watermarked Synthetic Dataset",
            "Synthetic data distilled out of a closed-source model. The provider's watermark is still in it — scrub it in a data tower before pretraining, or the weights come out contaminated.");
    public static final ItemEntry<SyntheticDatasetItem> DISTILLED_SYNTHETIC_DATASET = registerSynthetic(
            "distilled_synthetic_dataset", "Distilled Synthetic Dataset",
            "Distilled synthetic data with the watermark scrubbed off. Feeds the tensor pretraining cluster at double speed, no quality loss.");

    // 0.3 — IV self-built compute: air-cooled datacenter chain.
    public static final ItemEntry<TooltipItem> IV_COMPUTE_BLADE = register("iv_compute_blade",
            "IV Compute Blade", "Hot-swappable IV air-cooled compute blade. Each grants 6 CWU/t in a compute rack.");
    public static final ItemEntry<TooltipItem> GREEN_SNACK_PACK = register("green_snack_pack",
            "Green Snack Pack", "Machine-room mascot snack. Keep one in the compute rack slot for tidy efficiency.");

    // 0.4 — IV closed-source cloud: identity and Tokens.
    public static final ItemEntry<CredentialCardItem> API_CREDENTIAL_CARD = registerCard(
            "api_credential_card", CredentialCardItem::new, "API Credential Card",
            "item.hypercluster.api_credential_card.tooltip",
            "Bind it against a satellite station controller, then keep it in the station's credential slot to operate your cloud account.",
            "item.hypercluster.api_credential_card.bound", "Bound account: %s",
            "item.hypercluster.api_credential_card.unbound", "Unbound — use it on a satellite station controller.");
    public static final ItemEntry<TokenCreditCardItem> TOKEN_CREDIT_CARD = registerCard(
            "token_credit_card", TokenCreditCardItem::new, "Token Credit Card",
            "item.hypercluster.token_credit_card.tooltip",
            "Carries Tokens between your pocket and a satellite station's card slot.",
            "item.hypercluster.token_credit_card.value", "Stored Tokens: %s");

    // 0.6 — LuV training: liquid-cooled blades and the open-weight model artifact.
    public static final ItemEntry<TooltipItem> LUV_LIQUID_BLADE = register("luv_liquid_blade",
            "LuV Liquid-Cooled Blade",
            "Cold-plate liquid-cooled compute blade. Each blade grants 16 CWU/t in a Tier III liquid rack.");
    public static final ItemEntry<OpenWeightModuleItem> OPEN_WEIGHT_MODULE = registerModule(
            "open_weight_module", "Open-Weight Module",
            "item.hypercluster.open_weight_module.tooltip",
            "A trained open-weight model checkpoint. Its NBT records the domain, precision, training version, model identity, quantisation level, red-team certification, GRPO reinforcement and weight-quality flags.",
            "item.hypercluster.open_weight_module.summary", "%s · %s · v%s",
            "item.hypercluster.open_weight_module.model", "Model: %s",
            "item.hypercluster.open_weight_module.quant", "Quantised: %s (half the VRAM per step, irreversible)",
            "item.hypercluster.open_weight_module.cert", "Red-team certification: %s",
            "item.hypercluster.open_weight_module.grpo", "GRPO self-play: level %s",
            "item.hypercluster.open_weight_module.balanced", "Balanced domain mix: stronger deployed by-product bonus.",
            "item.hypercluster.open_weight_module.overfit",
            "Overfit (level %s): fed a single domain too long — weaker deployed bonus.",
            "item.hypercluster.open_weight_module.watermark",
            "Provider watermark in the weights: weaker deployed bonus, alert on deployment.");

    // 0.6.1 — TB-scale cluster memory and the uncensored-model patch card.
    public static final ItemEntry<TooltipItem> IV_HBM_MODULE = register("iv_hbm_module",
            "IV HBM Module",
            "4 TB of high-bandwidth cluster memory. Four of them fill one memory rack (16 TB).");
    public static final ItemEntry<TooltipItem> LUV_HBM_MODULE = register("luv_hbm_module",
            "LuV HBM Module",
            "16 TB of high-bandwidth cluster memory. Four of them fill one memory rack (64 TB).");
    public static final ItemEntry<TooltipItem> JAILBREAK_CARD = register("jailbreak_card",
            "Jailbreak Patch Card",
            "Unlocks whitelisted dangerous chemistry rounds on a morally-refusing closed-source model, and sharpens red-team jailbreak mining.");

    private HyperClusterItems() {}

    public static void init() {
        // Patchouli manual metadata keys (used only when Patchouli is installed; zero hard dependency).
        HyperCluster.REGISTRATE.addRawLang("book.hypercluster.hypercluster_manual.name", "HyperCluster Tech Manual");
        HyperCluster.REGISTRATE.addRawLang("book.hypercluster.hypercluster_manual.subtitle",
                "HV–IV Telemetry, Datacenters & Cloud Uplink");
        HyperCluster.REGISTRATE.addRawLang("book.hypercluster.hypercluster_manual.landing",
                "This manual covers the HV through IV computing chain currently implemented in GregTech HyperCluster.$(br2)" +
                        "It walks through gathering telemetry from HV ore washing and burning edge chips, purifying datasets with LoRA fine-tuning and red-team alignment in EV, and scaling into either an IV air-cooled datacenter or a closed-source cloud satellite station.$(br2)" +
                        "Check EMI / JEI for full recipe lookups and multiblock previews.");

        // 0.6.6 — the NBT contracts of the LoRA card and the dataset, plus the model families.
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.lora_card.family", "Family: %s");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.lora_card.rank", "Rank: %s");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.lora_card.domains", "Domains: %s");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.lora_card.merged",
                "Merged card: every listed domain takes effect at 75% of the rank bonus, for 75% of two cards' VRAM.");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.lora_card.backdoor",
                "Backdoor: engraved from poisoned samples — extra power draw, weaker bonus, scrap noise. A red-team pass patches it.");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.dataset.poisoned",
                "Poisoned samples mixed in: engrave it without a red-team scan and the LoRA card carries a backdoor.");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.family.qwen", "Qwen");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.family.deepseek", "DeepSeek");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.model.family.glm", "GLM");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.lora.rank.low", "Low (×2 bonus)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.lora.rank.mid", "Mid (×3 bonus, 1.5× VRAM)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.lora.rank.high", "High (×4 bonus, 2× VRAM)");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.training.domain.metallurgy", "Metallurgy");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.training.domain.assembly", "Assembly");
        // 0.6.6 — the red-team security certification grades of an open-weight module.
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cert.none", "None");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cert.c", "Grade C");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cert.b", "Grade B");
        HyperCluster.REGISTRATE.addRawLang("hypercluster.cert.a", "Grade A");
        // 0.6.8 — the synthetic distillation data and the module weight-quality flags.
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.synthetic_dataset.domain", "Distilled for: %s");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.synthetic_dataset.watermarked",
                "Provider watermark inside — pretraining on this contaminates the weights.");
        HyperCluster.REGISTRATE.addRawLang("item.hypercluster.synthetic_dataset.distilled",
                "Watermark scrubbed: pretrains at double speed, quality untouched.");
    }

    /** 0.6.8 — a synthetic distillation dataset: same registration, NBT-aware item class. */
    private static ItemEntry<SyntheticDatasetItem> registerSynthetic(String name, String englishName,
                                                                     String englishTooltip) {
        return registerItem(name, SyntheticDatasetItem::new, englishName, englishTooltip);
    }

    private static ItemEntry<TooltipItem> register(String name, String englishName, String englishTooltip) {
        return registerItem(name, TooltipItem::new, englishName, englishTooltip);
    }

    /** 0.6.6 — a high-purity dataset: same registration, but an NBT-aware item class. */
    private static ItemEntry<HighPurityDatasetItem> registerDataset(String name, String englishName,
                                                                    String englishTooltip) {
        return registerItem(name, HighPurityDatasetItem::new, englishName, englishTooltip);
    }

    /** 0.6.6 — a LoRA card for one domain, or the merged card when {@code domain} is null. */
    private static ItemEntry<LoraCardItem> registerLora(String name, @Nullable TelemetryDomain domain,
                                                        String englishName, String englishTooltip) {
        return registerItem(name, properties -> new LoraCardItem(properties, domain), englishName,
                englishTooltip);
    }

    private static <T extends net.minecraft.world.item.Item> ItemEntry<T> registerItem(String name,
                                                                                       Function<net.minecraft.world.item.Item.Properties, T> factory,
                                                                                       String englishName,
                                                                                       String englishTooltip) {
        MutableComponent lang = HyperCluster.REGISTRATE.addRawLang("item.hypercluster." + name + ".tooltip",
                englishTooltip);
        assert lang != null;
        return HyperCluster.REGISTRATE
                .item(name, factory::apply)
                .model((context, provider) -> provider.withExistingParent(context.getName(),
                        provider.mcLoc("item/generated"))
                        .texture("layer0", provider.modLoc("item/" + context.getName())))
                .lang(englishName)
                .register();
    }

    /** Cards with their own NBT item classes: same model/lang treatment, tooltip keys passed raw. */
    private static <T extends net.minecraft.world.item.Item> ItemEntry<T> registerCard(String name,
                                                                                       com.tterrag.registrate.util.nullness.NonNullFunction<net.minecraft.world.item.Item.Properties, T> factory,
                                                                                       String englishName,
                                                                                       String... langKeyValuePairs) {
        for (int i = 0; i + 1 < langKeyValuePairs.length; i += 2) {
            HyperCluster.REGISTRATE.addRawLang(langKeyValuePairs[i], langKeyValuePairs[i + 1]);
        }
        return HyperCluster.REGISTRATE
                .item(name, factory)
                .model((context, provider) -> provider.withExistingParent(context.getName(),
                        provider.mcLoc("item/generated"))
                        .texture("layer0", provider.modLoc("item/" + context.getName())))
                .lang(englishName)
                .register();
    }

    /** 0.6 — the trained open-weight module: its own item class renders the NBT summary line. */
    private static ItemEntry<OpenWeightModuleItem> registerModule(String name, String englishName,
                                                                  String... langKeyValuePairs) {
        for (int i = 0; i + 1 < langKeyValuePairs.length; i += 2) {
            HyperCluster.REGISTRATE.addRawLang(langKeyValuePairs[i], langKeyValuePairs[i + 1]);
        }
        return HyperCluster.REGISTRATE
                .item(name, OpenWeightModuleItem::new)
                .model((context, provider) -> provider.withExistingParent(context.getName(),
                        provider.mcLoc("item/generated"))
                        .texture("layer0", provider.modLoc("item/" + context.getName())))
                .lang(englishName)
                .register();
    }
}
