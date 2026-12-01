package dev.hypercluster.common.machine.datacenter;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 0.6.6 · the cluster-memory reservation ledger (防双花).
 *
 * <p>
 * Before 0.6.6 the pretraining cluster and the MoE router only <i>asked</i> whether the pool was
 * large enough; nothing was ever taken out of it, so two consumers sharing one pool each saw the
 * whole capacity and both started — the same terabyte was sold twice. Since 0.6.6 a consumer
 * <b>reserves</b> its TB in the cabinets it can actually reach ({@link #acquire}), each cabinet
 * books the reservation against its online capacity, and every other consumer only ever sees the
 * remainder. A reservation that no longer fits is refused with OOM instead of degrading.
 *
 * <p>
 * <b>Where the truth lives.</b> Each {@link VramStorageRackMachine} persists its own ledger (owner
 * position → TB), so a cabinet always knows how much of its memory is used and how much is free,
 * even after a save/reload. The consumer mirrors the positions of the cabinets it reserved from
 * ({@link VramConsumer#reservedVramRacks()}) so it can release them even after its own structure
 * broke and it can no longer "reach" them. Reservations are keyed by the consumer's controller
 * position; one consumer holds at most one entry per cabinet.
 *
 * <p>
 * Pure bookkeeping on top of the cabinets' {@code reserve}/{@code release} primitives and the
 * existing {@link DatacenterOpticalNetwork#memoryRacks} topology — no new block, item or
 * capability is involved.
 */
public final class VramLedger {

    /** Ticks between a cabinet's sweeps for reservations whose consumer has vanished. */
    public static final int SWEEP_INTERVAL_TICKS = 200;

    private VramLedger() {}

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Queries //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * TB {@code consumer} holds across the cabinets it can reach right now. A cabinet that is
     * offline (no power, module pulled, maintenance) contributes nothing: its memory is not usable
     * this tick even though the reservation still stands in its ledger.
     */
    public static int heldBy(MultiblockControllerMachine consumer) {
        int held = 0;
        BlockPos owner = consumer.getPos();
        for (VramStorageRackMachine rack : DatacenterOpticalNetwork.memoryRacks(consumer)) {
            held += rack.reservedBy(owner);
        }
        return held;
    }

    /**
     * TB {@code consumer} could still take: the free capacity of every reachable cabinet plus
     * whatever the consumer already holds there (a re-reservation may keep its own share).
     */
    public static int headroomFor(MultiblockControllerMachine consumer) {
        int headroom = 0;
        BlockPos owner = consumer.getPos();
        for (VramStorageRackMachine rack : DatacenterOpticalNetwork.memoryRacks(consumer)) {
            headroom += rack.reservationHeadroom(owner);
        }
        return headroom;
    }

    /** TB nobody holds across the cabinets {@code consumer} can reach (the room's free memory). */
    public static int poolFreeFor(MultiblockControllerMachine consumer) {
        int free = 0;
        for (VramStorageRackMachine rack : DatacenterOpticalNetwork.memoryRacks(consumer)) {
            free += rack.getTerabytesFree();
        }
        return free;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Reservation //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Re-reserves exactly {@code terabytes} for {@code consumer}, filling the reachable cabinets
     * in topology order. All-or-nothing: the pass is simulated first, and when the reachable
     * headroom is short nothing is written and the caller reports OOM. A request of 0 TB simply
     * releases whatever the consumer held.
     *
     * @return {@code true} when the consumer now holds exactly {@code terabytes}
     */
    public static <T extends MultiblockControllerMachine & VramConsumer> boolean acquire(T consumer,
                                                                                         int terabytes) {
        int wanted = Math.max(0, terabytes);
        List<VramStorageRackMachine> racks = DatacenterOpticalNetwork.memoryRacks(consumer);
        BlockPos owner = consumer.getPos();
        // Simulate: the consumer's own current share counts as headroom for itself.
        int reachable = 0;
        for (VramStorageRackMachine rack : racks) {
            reachable += rack.reservationHeadroom(owner);
        }
        if (reachable < wanted) {
            return false;
        }
        // Commit in the same tick on the server thread, so nobody can slip in between.
        int left = wanted;
        consumer.reservedVramRacks().clear();
        for (VramStorageRackMachine rack : racks) {
            int take = Math.min(left, rack.reservationHeadroom(owner));
            rack.reserve(owner, take);
            if (take > 0) {
                consumer.reservedVramRacks().add(rack.getPos().immutable());
            }
            left -= take;
        }
        return true;
    }

    /**
     * Releases every reservation of {@code consumer}. Works from the consumer's own mirror list,
     * so a broken structure (which can no longer resolve its room) still frees its terabytes.
     */
    public static <T extends MultiblockControllerMachine & VramConsumer> void release(T consumer) {
        Level level = consumer.getLevel();
        BlockPos owner = consumer.getPos();
        for (BlockPos pos : consumer.reservedVramRacks()) {
            if (level != null && level.hasChunkAt(pos) &&
                    MetaMachine.getMachine(level, pos) instanceof VramStorageRackMachine rack) {
                rack.release(owner);
            }
        }
        consumer.reservedVramRacks().clear();
    }

    /**
     * True when the machine at {@code pos} may still hold a reservation: a formed {@link VramConsumer}.
     * An unloaded chunk cannot be verified and is left alone.
     */
    public static boolean isLiveConsumer(Level level, BlockPos pos) {
        if (level == null || !level.hasChunkAt(pos)) {
            return true;
        }
        return MetaMachine.getMachine(level, pos) instanceof VramConsumer consumer && consumer.isFormed();
    }
}
