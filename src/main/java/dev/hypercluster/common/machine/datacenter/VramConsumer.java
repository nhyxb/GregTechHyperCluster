package dev.hypercluster.common.machine.datacenter;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * 0.6.6 · a multiblock controller that occupies TB in the {@code hypercluster:vram_storage_rack}
 * cabinets it can reach.
 *
 * <p>
 * The cabinets keep the reservation ledger itself (see {@link VramLedger}); a consumer only
 * mirrors <i>which</i> cabinets it reserved from so it can release them after its own structure
 * broke. This type is also what lets a cabinet tell a live consumer from a leaked reservation
 * during its periodic sweep.
 */
public interface VramConsumer {

    /** True while the consumer's multiblock structure is formed (inherited from the controller). */
    boolean isFormed();

    /** TB the consumer must hold right now to keep doing what it is doing (0 = holds nothing). */
    int vramDemandTb();

    /** TB the consumer currently has reserved across its connected cabinets. */
    int vramReservedTb();

    /**
     * The mutable mirror of the cabinet positions this consumer reserved from. Owned by the
     * consumer (persisted); written only by {@link VramLedger#acquire}/{@link VramLedger#release}.
     */
    List<BlockPos> reservedVramRacks();
}
