package dev.hypercluster.common.data;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.HyperCluster;

import javax.annotation.Nullable;

/**
 * 0.6.6 · the four industrial domains of the telemetry chain.
 *
 * <p>
 * 0.1 introduced {@code mining} and 0.2 {@code chemical}; 0.6.6 completes the set with
 * {@code metallurgy} (electric blast furnace / alloy blast smelter / vacuum freezer / arc
 * furnace) and {@code assembly} (assembler / circuit assembler / assembly line / laser
 * engraver). Every domain owns the same five links — a telemetry log, a high-purity dataset, an
 * edge chip, an aligned edge chip and a LoRA card — and this enum is the single place that maps
 * between them, so no machine has to hard-code "mining or chemical" any more. Which native GT
 * machines feed which domain is decided in {@code TelemetrySettlement#domainOf}.
 *
 * <p>
 * Items are resolved by registry id on demand (the registrate entries live in
 * {@code HyperClusterItems}, whose class initialisation must not depend on this type).
 */
public enum TelemetryDomain {

    /** Ore processing: ore washer, macerator, centrifuge, sifter, electromagnetic separator. */
    MINING("mining"),
    /** Chemistry: (large) chemical reactor, distillation, cracking, pyrolyse. */
    CHEMICAL("chemical"),
    /** 0.6.6 · metallurgy: electric blast furnace, alloy blast smelter, vacuum freezer, arc furnace. */
    METALLURGY("metallurgy"),
    /** 0.6.6 · assembly: assembler, circuit assembler, assembly line, laser engraver. */
    ASSEMBLY("assembly");

    /** Path part of GCyM's alloy blast smelter recipe type id (that mod is optional, never linked). */
    public static final String ALLOY_BLAST_SMELTER_TYPE = "alloy_blast_smelter";

    /** Item tag of the four single-domain LoRA cards (the merge recipe's input; merged cards excluded). */
    public static final TagKey<Item> LORA_CARDS = ItemTags.create(
            new ResourceLocation(HyperCluster.MOD_ID, "lora_cards"));

    private final String id;

    TelemetryDomain(String id) {
        this.id = id;
    }

    /** The stable domain id used in recipe data and item NBT ({@code mining}, ...). */
    public String id() {
        return id;
    }

    /** Translation key of the domain's display name. */
    public String displayKey() {
        return "hypercluster.training.domain." + id;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // The five links of a domain //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public String logPath() {
        return id + "_telemetry_log";
    }

    public String datasetPath() {
        return "high_purity_" + id + "_dataset";
    }

    public String chipPath() {
        return id + "_edge_chip";
    }

    public String alignedChipPath() {
        return "aligned_" + id + "_edge_chip";
    }

    public String loraPath() {
        return id + "_lora_card";
    }

    public Item log() {
        return item(logPath());
    }

    public Item dataset() {
        return item(datasetPath());
    }

    public Item edgeChip() {
        return item(chipPath());
    }

    public Item alignedChip() {
        return item(alignedChipPath());
    }

    public Item loraCard() {
        return item(loraPath());
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(HyperCluster.MOD_ID, path));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Lookups //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** The domain with the given id, or {@code null}. */
    @Nullable
    public static TelemetryDomain byId(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (TelemetryDomain domain : values()) {
            if (domain.id.equals(id)) {
                return domain;
            }
        }
        return null;
    }

    /** The domain of a high-purity dataset stack; {@code null} for anything else. */
    @Nullable
    public static TelemetryDomain ofDataset(ItemStack stack) {
        return linkOf(stack, Link.DATASET);
    }

    /** The domain of a telemetry log stack; {@code null} for anything else. */
    @Nullable
    public static TelemetryDomain ofLog(ItemStack stack) {
        return linkOf(stack, Link.LOG);
    }

    /** The domain of an ordinary or aligned edge chip; {@code null} for anything else. */
    @Nullable
    public static TelemetryDomain ofEdgeChip(ItemStack stack) {
        TelemetryDomain ordinary = linkOf(stack, Link.CHIP);
        return ordinary != null ? ordinary : linkOf(stack, Link.ALIGNED_CHIP);
    }

    /** The domain engraved on a domain LoRA card; {@code null} for merged cards and other items. */
    @Nullable
    public static TelemetryDomain ofLoraCard(ItemStack stack) {
        return linkOf(stack, Link.LORA);
    }

    public static boolean isDataset(ItemStack stack) {
        return ofDataset(stack) != null;
    }

    public static boolean isEdgeChip(ItemStack stack) {
        return ofEdgeChip(stack) != null;
    }

    /** True for the red-team validated (circuit #4) variant of an edge chip. */
    public static boolean isAlignedChip(ItemStack stack) {
        return linkOf(stack, Link.ALIGNED_CHIP) != null;
    }

    private enum Link {
        LOG,
        DATASET,
        CHIP,
        ALIGNED_CHIP,
        LORA
    }

    @Nullable
    private static TelemetryDomain linkOf(ItemStack stack, Link link) {
        if (stack.isEmpty()) {
            return null;
        }
        for (TelemetryDomain domain : values()) {
            Item item = switch (link) {
                case LOG -> domain.log();
                case DATASET -> domain.dataset();
                case CHIP -> domain.edgeChip();
                case ALIGNED_CHIP -> domain.alignedChip();
                case LORA -> domain.loraCard();
            };
            if (stack.is(item)) {
                return domain;
            }
        }
        return null;
    }
}
