package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.world.item.Item;

import dev.hypercluster.common.data.TelemetryDomain;

import java.util.Locale;

/** Recipe domains and host-level deduplication for the telemetry hatch. */
public final class TelemetrySettlement {

    private TelemetrySettlement() {}

    /**
     * The host recipe type's domain: {@code mining} for the ore-processing chain, {@code chemical}
     * for the chemistry chain, and — since 0.6.6 — {@code metallurgy} for the electric blast
     * furnace, the alloy blast smelter, the vacuum freezer and the arc furnace, {@code assembly}
     * for the assembler, circuit assembler, assembly line and laser engraver; {@code null} for
     * types that never log.
     */
    public static String domainOf(GTRecipeType type) {
        if (type == null) {
            return null;
        }
        if (type == GTRecipeTypes.ORE_WASHER_RECIPES || type == GTRecipeTypes.MACERATOR_RECIPES ||
                type == GTRecipeTypes.THERMAL_CENTRIFUGE_RECIPES || type == GTRecipeTypes.CENTRIFUGE_RECIPES ||
                type == GTRecipeTypes.SIFTER_RECIPES || type == GTRecipeTypes.ELECTROMAGNETIC_SEPARATOR_RECIPES) {
            return TelemetryDomain.MINING.id();
        }
        if (type == GTRecipeTypes.CHEMICAL_RECIPES || type == GTRecipeTypes.LARGE_CHEMICAL_RECIPES ||
                type == GTRecipeTypes.DISTILLATION_RECIPES || type == GTRecipeTypes.CRACKING_RECIPES ||
                type == GTRecipeTypes.PYROLYSE_RECIPES) {
            return TelemetryDomain.CHEMICAL.id();
        }
        // 0.6.6 — metallurgy: EBF, vacuum freezer and arc furnace are GTCEu's own types; the alloy
        // blast smelter belongs to GCyM (never a dependency), so it is recognised by type id.
        if (type == GTRecipeTypes.BLAST_RECIPES || type == GTRecipeTypes.VACUUM_RECIPES ||
                type == GTRecipeTypes.ARC_FURNACE_RECIPES || isAlloyBlastSmelter(type)) {
            return TelemetryDomain.METALLURGY.id();
        }
        // 0.6.6 — assembly.
        if (type == GTRecipeTypes.ASSEMBLER_RECIPES || type == GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES ||
                type == GTRecipeTypes.ASSEMBLY_LINE_RECIPES || type == GTRecipeTypes.LASER_ENGRAVER_RECIPES) {
            return TelemetryDomain.ASSEMBLY.id();
        }
        return null;
    }

    /** True for GCyM's alloy blast smelter recipe type (matched by id; the mod is optional). */
    private static boolean isAlloyBlastSmelter(GTRecipeType type) {
        return type.registryName.toString().toLowerCase(Locale.ROOT)
                .endsWith(":" + TelemetryDomain.ALLOY_BLAST_SMELTER_TYPE);
    }

    /** The log item of a domain, or {@code null} for unknown domains. */
    public static Item logItemOf(String domain) {
        TelemetryDomain known = TelemetryDomain.byId(domain);
        return known == null ? null : known.log();
    }

    /**
     * Deduplicates the telemetry parts of one host: several hatches on the same controller settle
     * one batch together and exactly one of them (the lowest-positioned one) books the log.
     */
    public static boolean shouldBook(TelemetryHatchMachine self, IMultiController controller) {
        if (controller == null) {
            return false;
        }
        TelemetryHatchMachine primary = null;
        for (IMultiPart part : controller.getParts()) {
            if (part instanceof TelemetryHatchMachine hatch &&
                    (primary == null || hatch.getPos().compareTo(primary.getPos()) < 0)) {
                primary = hatch;
            }
        }
        return primary == self;
    }
}
