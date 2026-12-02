package dev.hypercluster.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.datacenter.VramRating;
import dev.hypercluster.common.machine.datacenter.VramStorageRackMachine;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.machine.training.TensorPretrainingClusterMachine;
import dev.hypercluster.common.machine.training.TrainingRating;
import dev.hypercluster.common.model.AIModels;

/**
 * 0.6.6 acceptance: cluster VRAM is <b>reserved</b>, never oversold (防双花).
 *
 * <p>
 * Before 0.6.6 the pretraining cluster and the MoE router only checked whether the pool was large
 * enough, so two consumers sharing a pool both saw the full capacity and both started. These tests
 * pin the reservation contract: every consumer books real terabytes in the cabinets it reaches,
 * another consumer only ever sees the remainder, and stopping (停机), pulling the weights or
 * losing modules hands the memory back or shrinks it — never more than what is installed.
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(HyperCluster.MOD_ID)
public class VramReservationTests {

    public static final String VRAM_BATCH = "hypercluster_066_vram";

    /** The 96 TB job floor: two full LuV cabinets (2 x 64 TB) clear it. */
    private static final int VRAM_RACK_PAIR_TB = VramRating.TRAINING_JOB_TB;

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. two routers cannot oversell one shared pool //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = VRAM_BATCH, timeoutTicks = 500)
    public static void routersCannotOversellSharedPool(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 13);
        TopologyTests.VramParts first = TopologyTests.placeVramRack(helper, 8, 1, 1);
        TopologyTests.VramParts second = TopologyTests.placeVramRack(helper, 8, 1, 6);
        TopologyTests.MoE left = TopologyTests.placeMoeRouter(helper, 1, 1, 1);
        TopologyTests.MoE right = TopologyTests.placeMoeRouter(helper, 1, 1, 7);
        for (TopologyTests.VramParts rack : new TopologyTests.VramParts[] { first, second }) {
            TopologyTests.primeEnergyForTest(rack.energyHatch(), helper, 20, 500);
        }
        TopologyTests.primeEnergyForTest(left.energyHatch(), helper, 20, 500);
        TopologyTests.primeEnergyForTest(right.energyHatch(), helper, 20, 500);

        helper.runAtTickTime(40, () -> {
            for (TopologyTests.VramParts rack : new TopologyTests.VramParts[] { first, second }) {
                for (int slot = 0; slot < VramRating.HBM_SLOTS; slot++) {
                    rack.controller().getModuleSlot()
                            .setStackInSlot(slot, new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
                }
                TopologyTests.ensureFormed(rack.controller());
            }
            TopologyTests.ensureFormed(left.controller());
            TopologyTests.ensureFormed(right.controller());
            // Both routers deploy the 64 TB DeepSeek Pro; no compute is present, so each stays in
            // LOADING — but LOADING already books its whole footprint.
            left.controller().getModelSlot().setStackInSlot(0, deepSeekPro());
            right.controller().getModelSlot().setStackInSlot(0, deepSeekPro());
        });

        helper.runAtTickTime(140, () -> {
            // A cabinet (and a router) settles its state on the tick after the modules change.
            helper.assertTrue(first.controller().getTerabytesOnline() == VramRating.LUV_RACK_TB &&
                    second.controller().getTerabytesOnline() == VramRating.LUV_RACK_TB,
                    "two full LuV cabinets must bring 64 + 64 TB online, got " +
                            first.controller().getTerabytesOnline() + " + " +
                            second.controller().getTerabytesOnline());
            helper.assertTrue(left.controller().getState() == MoeRouterRackMachine.State.LOADING &&
                    right.controller().getState() == MoeRouterRackMachine.State.LOADING,
                    "without compute both routers wait in LOADING, got " + left.controller().getState() + " / " +
                            right.controller().getState());
            helper.assertTrue(left.controller().reservedTerabytes() == 64 &&
                    right.controller().reservedTerabytes() == 64,
                    "each router must hold its own 64 TB, got " + left.controller().reservedTerabytes() + " / " +
                            right.controller().reservedTerabytes());
            int reserved = first.controller().getTerabytesReserved() + second.controller().getTerabytesReserved();
            int free = first.controller().getTerabytesFree() + second.controller().getTerabytesFree();
            helper.assertTrue(reserved == 128 && free == 0,
                    "the pool is exactly booked: reserved=" + reserved + " free=" + free);
            // The per-cabinet invariant: a cabinet never promises more than its modules hold.
            for (TopologyTests.VramParts rack : new TopologyTests.VramParts[] { first, second }) {
                helper.assertTrue(rack.controller().getTerabytesReserved() <=
                        rack.controller().getTerabytesInstalled(),
                        "a cabinet must never be oversold, got " + rack.controller().getTerabytesReserved() +
                                " of " + rack.controller().getTerabytesInstalled() + " TB");
            }
            System.out.printf("[HC-066] no oversell: two 64 TB routers book 128/128 TB%n");
        });

        // Pulling the weights gives the terabytes back at once (逐出释放).
        helper.runAtTickTime(180, () -> right.controller().getModelSlot().setStackInSlot(0, ItemStack.EMPTY));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(right.controller().reservedTerabytes() == 0,
                    "an emptied router must hold nothing, got " + right.controller().reservedTerabytes());
            helper.assertTrue(first.controller().getTerabytesFree() + second.controller().getTerabytesFree() == 64,
                    "the pulled 64 TB must be free again");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. a running cluster really holds its pool, and 停机 / 恢复 gives it back and retakes it //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = VRAM_BATCH, timeoutTicks = 700)
    public static void clusterReservesReleasesAndRetakesVram(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 13);
        TrainingTests.ClusterParts cluster = TrainingTests.placeTensorCluster(helper, 1, 1, 1);
        TopologyTests.VramParts near = TopologyTests.placeVramRack(helper, 8, 1, 1);
        TopologyTests.VramParts far = TopologyTests.placeVramRack(helper, 8, 1, 6);
        TopologyTests.LiquidRackParts compute = TopologyTests.placeLiquidRack(helper, 1, 1, 8);
        TopologyTests.primeEnergyForTest(cluster.energyHatch(), helper, 20, 700);
        TopologyTests.primeEnergyForTest(near.energyHatch(), helper, 20, 700);
        TopologyTests.primeEnergyForTest(far.energyHatch(), helper, 20, 700);
        TopologyTests.primeEnergyForTest(compute.energyHatch(), helper, 20, 700);

        helper.runAtTickTime(60, () -> {
            for (TopologyTests.VramParts rack : new TopologyTests.VramParts[] { near, far }) {
                for (int slot = 0; slot < VramRating.HBM_SLOTS; slot++) {
                    rack.controller().getModuleSlot()
                            .setStackInSlot(slot, new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
                }
                TopologyTests.ensureFormed(rack.controller());
            }
            TopologyTests.ensureFormed(compute.controller());
            for (int slot = 0; slot < 4; slot++) {
                compute.controller().getBladeInventory()
                        .setStackInSlot(slot, new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()));
            }
            compute.fluidHatch().tank
                    .setFluidInTank(0, com.gregtechceu.gtceu.common.data.GTMaterials.DistilledWater.getFluid(32000));
            TopologyTests.ensureFormed(cluster.controller());
            helper.assertTrue(cluster.controller().isFormed(),
                    "the cluster must form (err=" + TopologyTests.multiblockError(cluster.controller()) + ")");
            cluster.inputBus().getInventory().setStackInSlot(0,
                    new ItemStack(HyperClusterItems.HIGH_PURITY_MINING_DATASET.get()));
            cluster.fluidHatch().tank
                    .setFluidInTank(0, com.gregtechceu.gtceu.common.data.GTMaterials.DistilledWater.getFluid(32000));
        });

        helper.runAtTickTime(200, () -> {
            helper.assertTrue(cluster.controller().getState() == TensorPretrainingClusterMachine.RunState.TRAINING,
                    "a 96 TB job on a 128 TB room must run, got " + cluster.controller().getState());
            helper.assertTrue(cluster.controller().reservedTerabytes() >= VRAM_RACK_PAIR_TB,
                    "the running job must hold at least 96 TB, got " +
                            cluster.controller().reservedTerabytes());
            int free = near.controller().getTerabytesFree() + far.controller().getTerabytesFree();
            helper.assertTrue(free <= 128 - VRAM_RACK_PAIR_TB,
                    "the room must show the job's footprint as used, free=" + free);
            System.out.printf("[HC-066] cluster holds %d TB while running, %d TB free%n",
                    cluster.controller().reservedTerabytes(), free);
        });

        // 停机 releases the terabytes immediately.
        helper.runAtTickTime(240, () -> cluster.controller().getRecipeLogic().setWorkingEnabled(false));
        helper.runAtTickTime(320, () -> {
            helper.assertTrue(cluster.controller().reservedTerabytes() == 0,
                    "a paused cluster must release its memory, got " + cluster.controller().reservedTerabytes());
            helper.assertTrue(cluster.controller().getState() == TensorPretrainingClusterMachine.RunState.PAUSED,
                    "a paused cluster reports PAUSED, got " + cluster.controller().getState());
            helper.assertTrue(near.controller().getTerabytesFree() + far.controller().getTerabytesFree() == 128,
                    "the whole room must be free again");
        });

        // Switching back on takes it again (the checkpoint resumes, the reservation is re-booked).
        helper.runAtTickTime(360, () -> cluster.controller().getRecipeLogic().setWorkingEnabled(true));
        helper.runAtTickTime(460, () -> {
            helper.assertTrue(cluster.controller().reservedTerabytes() >= VRAM_RACK_PAIR_TB,
                    "a resumed run must take its memory again, got " + cluster.controller().reservedTerabytes());
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. losing modules shrinks the ledger — a cabinet is never oversold //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = VRAM_BATCH, timeoutTicks = 500)
    public static void pulledModulesShrinkTheLedger(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 13);
        TopologyTests.VramParts rack = TopologyTests.placeVramRack(helper, 8, 1, 1);
        TopologyTests.MoE router = TopologyTests.placeMoeRouter(helper, 1, 1, 1);
        TopologyTests.primeEnergyForTest(rack.energyHatch(), helper, 20, 500);
        TopologyTests.primeEnergyForTest(router.energyHatch(), helper, 20, 500);

        helper.runAtTickTime(40, () -> {
            for (int slot = 0; slot < VramRating.HBM_SLOTS; slot++) {
                rack.controller().getModuleSlot()
                        .setStackInSlot(slot, new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
            }
            TopologyTests.ensureFormed(rack.controller());
            TopologyTests.ensureFormed(router.controller());
            router.controller().getModelSlot().setStackInSlot(0, deepSeekPro());
        });

        helper.runAtTickTime(140, () -> {
            helper.assertTrue(rack.controller().getTerabytesReserved() == 64,
                    "the 64 TB deployment must be booked, got " + rack.controller().getTerabytesReserved());
            VramStorageRackMachine cabinet = rack.controller();
            helper.assertTrue(cabinet.getTerabytesReserved() <= cabinet.getTerabytesInstalled(),
                    "no cabinet may be oversold before the module leaves");
        });

        // Pulling one 16 TB module leaves 48 TB installed: the ledger must shrink with it.
        helper.runAtTickTime(180, () -> rack.controller().getModuleSlot().setStackInSlot(3, ItemStack.EMPTY));
        helper.runAtTickTime(300, () -> {
            VramStorageRackMachine cabinet = rack.controller();
            helper.assertTrue(cabinet.getTerabytesInstalled() == 3 * VramRating.LUV_HBM_TB,
                    "three modules must be 48 TB, got " + cabinet.getTerabytesInstalled());
            helper.assertTrue(cabinet.getTerabytesReserved() <= cabinet.getTerabytesInstalled(),
                    "a shrunken cabinet must never stay oversold, got " + cabinet.getTerabytesReserved() +
                            " of " + cabinet.getTerabytesInstalled() + " TB");
            helper.assertTrue(router.controller().getState() == MoeRouterRackMachine.State.OOM,
                    "a router short of its footprint reports OOM, got " + router.controller().getState());
            System.out.printf("[HC-066] module pulled: installed=%d TB reserved=%d TB -> %s%n",
                    cabinet.getTerabytesInstalled(), cabinet.getTerabytesReserved(),
                    router.controller().getState());
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Helpers //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** One open-weight module of the 64 TB DeepSeek-V6767 Pro (the biggest open deployment). */
    private static ItemStack deepSeekPro() {
        return OpenWeightModuleItem.create(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()), "mining",
                TrainingRating.PRECISION, 1, 1, AIModels.DEEPSEEK_V6767_PRO.id().toString());
    }
}
