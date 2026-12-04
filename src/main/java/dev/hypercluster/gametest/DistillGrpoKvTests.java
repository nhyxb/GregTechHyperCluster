package dev.hypercluster.gametest;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fluids.FluidStack;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.cloud.DistillPlan;
import dev.hypercluster.common.data.HyperClusterFluids;
import dev.hypercluster.common.data.HyperClusterMachines;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.item.SyntheticDatasetItem;
import dev.hypercluster.common.machine.cloud.ApiSatelliteStationMachine;
import dev.hypercluster.common.machine.datacenter.ContextCompressorMachine;
import dev.hypercluster.common.machine.datacenter.KvCacheRating;
import dev.hypercluster.common.machine.datacenter.LiquidDatacenterRating;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.machine.training.DomainMix;
import dev.hypercluster.common.machine.training.GrpoPlan;
import dev.hypercluster.common.machine.training.TensorPretrainingClusterMachine;
import dev.hypercluster.common.machine.training.TrainingRating;

import java.util.UUID;

import static dev.hypercluster.gametest.CloudServiceTests.boundCard;
import static dev.hypercluster.gametest.CloudServiceTests.ensure;
import static dev.hypercluster.gametest.CloudServiceTests.metaMachine;
import static dev.hypercluster.gametest.CloudServiceTests.placeStation;
import static dev.hypercluster.gametest.CloudServiceTests.primeStationEnergy;
import static dev.hypercluster.gametest.TopologyTests.MoE;
import static dev.hypercluster.gametest.TopologyTests.placeLiquidRack;
import static dev.hypercluster.gametest.TopologyTests.placeMoeRouter;
import static dev.hypercluster.gametest.TopologyTests.primeEnergyForTest;
import static dev.hypercluster.gametest.TrainingTests.ensureFormed;

/**
 * 0.6.8 — the closed-source distillation risk game, GRPO self-play and the KV Cache loop.
 *
 * <ul>
 * <li>the pure contracts: suspicion growth with the streak bonus, cover-traffic relief, the lazy
 * decay, the 403 threshold, the rotation threshold, the domain-mix verdicts and the GRPO math;</li>
 * <li>the ledger's distillation counters: accumulation, cover rounds, the 403 ban trip (blocks
 * new sessions at every station), the post-ban carry-over and the whole NBT round-trip;</li>
 * <li>a live distilled round at a station: Tokens billed, the watermarked synthetic twin of the
 * consumed domain exported, suspicion booked — then an ordinary round washing suspicion off as
 * cover traffic;</li>
 * <li>credential rotation: a suspicious active card is rotated away automatically while a clean
 * card sits in the rack;</li>
 * <li>the data tower's watermark wash: the scrubbed twin comes out with the input's domain and
 * without the watermark;</li>
 * <li>GRPO self-play: the module comes back one reinforcement level higher (persisted NBT), the
 * cap refuses with GRPO_CAPPED;</li>
 * <li>the KV Cache loop: a resident router exhausts hot KV fluid and consumes compressed KV Cache
 * to advance its cold start. The LuV compressor returns compressed fluid using native CWU/t.</li>
 * </ul>
 *
 * <p>
 * Ledger state is per-save global, so every live batch runs in its own sub-batch like the 0.4
 * cloud suite does, and every account is a throwaway random UUID.
 */
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
@net.minecraftforge.gametest.GameTestHolder(HyperCluster.MOD_ID)
public class DistillGrpoKvTests {

    public static final String BATCH = "hypercluster_068_distill_grpo_kv";

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. the pure contracts //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH + "_01_pure", timeoutTicks = 100)
    public static void distillGrpoDomainMixContracts(GameTestHelper helper) {
        // DistillPlan: suspicion, streak bonus (capped), cover relief, decay, thresholds.
        helper.assertTrue(DistillPlan.suspicionAfter(0, 0) == DistillPlan.ROUND_SUSPICION,
                "a fresh streak pays no extra");
        helper.assertTrue(DistillPlan.suspicionAfter(2, 1) ==
                2 + DistillPlan.ROUND_SUSPICION + DistillPlan.STREAK_EXTRA,
                "a consecutive round adds the streak extra");
        helper.assertTrue(DistillPlan.suspicionAfter(2, 99) ==
                2 + DistillPlan.ROUND_SUSPICION + DistillPlan.STREAK_CAP,
                "the streak bonus must cap at " + DistillPlan.STREAK_CAP);
        helper.assertTrue(DistillPlan.relieved(10) == 10 - DistillPlan.COVER_RELIEF,
                "a cover round relieves suspicion");
        helper.assertTrue(DistillPlan.relieved(1) == 0, "relief floors at zero");
        helper.assertTrue(DistillPlan.decayed(10, DistillPlan.DECAY_TICKS * 3) == 7,
                "decay removes one point per quiet window");
        helper.assertTrue(DistillPlan.decayed(10, 0) == 10, "no quiet ticks, no decay");
        helper.assertTrue(DistillPlan.bans(DistillPlan.SUSPICION_LIMIT) &&
                !DistillPlan.bans(DistillPlan.SUSPICION_LIMIT - 1),
                "the 403 ban trips exactly at the limit");
        helper.assertTrue(DistillPlan.shouldRotate(DistillPlan.SOFT_SUSPICION) &&
                !DistillPlan.shouldRotate(DistillPlan.SOFT_SUSPICION - 1),
                "rotation pre-triggers at the soft threshold");

        // GrpoPlan: clamps, bonuses, round scaling.
        helper.assertTrue(GrpoPlan.clampLevel(7) == GrpoPlan.MAX_LEVEL &&
                GrpoPlan.clampLevel(-2) == 0, "levels clamp into 0..MAX");
        helper.assertTrue(GrpoPlan.canReinforce(GrpoPlan.MAX_LEVEL - 1) &&
                !GrpoPlan.canReinforce(GrpoPlan.MAX_LEVEL), "the cap refuses beyond MAX");
        helper.assertTrue(GrpoPlan.nextLevel(2) == 3, "next level increments");
        helper.assertTrue(GrpoPlan.chanceBonus(2) == 2 * GrpoPlan.CHANCE_BONUS_PER_LEVEL &&
                GrpoPlan.discountBonus(3) == 3 * GrpoPlan.DISCOUNT_BONUS_PER_LEVEL,
                "bonuses scale linearly with the level");
        helper.assertTrue(GrpoPlan.roundTicks(null) == GrpoPlan.BASE_ROUND_TICKS,
                "a null model keeps the base round");

        // DomainMix: pack/push, streak, distinct, verdicts.
        long window = DomainMix.EMPTY;
        helper.assertTrue(DomainMix.headStreak(window) == 0, "a virgin window has no streak");
        helper.assertTrue(DomainMix.overfitLevel(window) == 0, "a virgin window has no penalty");
        for (int i = 0; i < 2; i++) {
            window = DomainMix.push(window, TelemetryDomain.MINING);
        }
        helper.assertTrue(DomainMix.headStreak(window) == 2 && DomainMix.overfitLevel(window) == 0,
                "two same-domain runs do not overfit yet");
        window = DomainMix.push(window, TelemetryDomain.MINING);
        helper.assertTrue(DomainMix.overfitLevel(window) == 1,
                "the third consecutive run stamps overfit level 1");
        window = DomainMix.push(window, TelemetryDomain.MINING);
        helper.assertTrue(DomainMix.overfitLevel(window) == DomainMix.MAX_OVERFIT,
                "a deeper streak caps at MAX_OVERFIT");
        // 5 mining + chemical + metallurgy + assembly (window 8) = all four seen: balanced wins.
        window = DomainMix.push(window, TelemetryDomain.CHEMICAL);
        window = DomainMix.push(window, TelemetryDomain.METALLURGY);
        window = DomainMix.push(window, TelemetryDomain.ASSEMBLY);
        helper.assertTrue(DomainMix.isBalanced(window) && DomainMix.distinctDomains(window) == 4,
                "a window covering all four domains is balanced");
        DomainMix.Verdict verdict = DomainMix.verdictAfter(window, TelemetryDomain.MINING);
        helper.assertTrue(verdict.balanced() && verdict.overfit() == 0,
                "balanced clears the penalty and grants the bonus");
        ItemStack module = OpenWeightModuleItem.create(
                new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()), "mining", "fp16", 1, 1);
        ItemStack stamped = verdict.applyTo(module);
        helper.assertTrue(OpenWeightModuleItem.isBalanced(stamped) &&
                OpenWeightModuleItem.overfit(stamped) == 0, "the balanced verdict stamps the bonus");
        long narrow = DomainMix.EMPTY;
        for (int i = 0; i < 4; i++) {
            narrow = DomainMix.push(narrow, TelemetryDomain.MINING);
        }
        ItemStack overfit = DomainMix.verdictAfter(narrow, TelemetryDomain.MINING).applyTo(module);
        helper.assertTrue(!OpenWeightModuleItem.isBalanced(overfit) &&
                OpenWeightModuleItem.overfit(overfit) == DomainMix.MAX_OVERFIT,
                "a single-domain window stamps the penalty, not the bonus");

        // KV Cache contract: production, cold-start advance, compression ratio, coolant.
        helper.assertTrue(KvCacheRating.productionMbPerTick(false) == KvCacheRating.BASE_MB_PER_TICK,
                "a plain resident tick produces the base rate");
        helper.assertTrue(
                KvCacheRating.productionMbPerTick(true) == KvCacheRating.BASE_MB_PER_TICK * 2,
                "DeepThink doubles the long-context exhaust");
        helper.assertTrue(KvCacheRating.loadTicksAdvanced(1, 4) == 5,
                "every mB of compressed cache buys one extra cold-start tick");
        helper.assertTrue(KvCacheRating.compressedOutput(KvCacheRating.COMPRESS_INPUT_MB) ==
                KvCacheRating.COMPRESS_OUTPUT_MB, "the compressor squeezes 4:1");
        helper.assertTrue(KvCacheRating.compressedOutput(50) == 0,
                "a partial intake produces nothing");
        helper.assertTrue(LiquidDatacenterRating.coolantEfficiency("hypercluster:compressed_kv_cache") ==
                LiquidDatacenterRating.COMPRESSED_KV_CACHE_EFFICIENCY,
                "compressed KV Cache is a valid premium cold-plate fill");
        helper.assertTrue(LiquidDatacenterRating.coolantEfficiency("hypercluster:kv_cache_thermal_fluid") == 0.0,
                "hot KV Cache is NOT a cold-plate fill");

        // The weight-quality NBT contract on the module item.
        ItemStack reinforced = OpenWeightModuleItem.reinforce(
                OpenWeightModuleItem.reinforce(OpenWeightModuleItem.reinforce(module)));
        helper.assertTrue(OpenWeightModuleItem.grpo(reinforced) == GrpoPlan.MAX_LEVEL,
                "three rounds stamp level 3");
        helper.assertTrue(OpenWeightModuleItem.grpo(OpenWeightModuleItem.reinforce(reinforced)) ==
                GrpoPlan.MAX_LEVEL, "reinforcement never exceeds the cap");
        helper.assertTrue(OpenWeightModuleItem.isWatermarked(OpenWeightModuleItem.markWatermarked(module)) &&
                !OpenWeightModuleItem.isWatermarked(module), "the watermark stamp is a copy flag");
        // The duplication contract: quality travels with the weights.
        ItemStack clone = OpenWeightModuleItem.cloneIdentity(reinforced, new ItemStack(Items.PAPER));
        helper.assertTrue(OpenWeightModuleItem.grpo(clone) == GrpoPlan.MAX_LEVEL &&
                OpenWeightModuleItem.isBalanced(clone) == OpenWeightModuleItem.isBalanced(reinforced),
                "a duplicated module carries the same quality flags");

        System.out.printf("[HC-068] pure: distill risk + grpo + domain mix + kv contracts OK%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. the ledger's distillation risk counters //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH + "_02_risk", timeoutTicks = 100)
    public static void ledgerDistillRiskGame(GameTestHelper helper) {
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
        UUID player = UUID.randomUUID();

        helper.assertTrue(ledger.suspicionOf(player) == 0, "a fresh account is clean");
        int s = ledger.onDistillRound(player);
        helper.assertTrue(s == DistillPlan.suspicionAfter(0, 0), "the first round books the base");
        s = ledger.onDistillRound(player);
        helper.assertTrue(s == DistillPlan.suspicionAfter(DistillPlan.ROUND_SUSPICION, 1),
                "a consecutive round books the streak extra");
        helper.assertTrue(ledger.distillStreakOf(player) == 2, "the streak counts consecutive rounds");

        // Cover traffic: relief + streak reset.
        s = ledger.onCoverRound(player);
        helper.assertTrue(s == DistillPlan.relieved(s + DistillPlan.COVER_RELIEF),
                "the cover round relieves by the contract amount");
        helper.assertTrue(ledger.distillStreakOf(player) == 0, "the cover round resets the streak");

        // The 403 ban: trip at the limit, block sessions, keep a carry-over, persist.
        int pumped = s;
        while (!DistillPlan.bans(pumped)) {
            pumped = ledger.onDistillRound(player);
        }
        helper.assertTrue(ledger.checkDistillBan(player),
                "crossing the limit must trip the 403 ban on settle");
        helper.assertTrue(ledger.isBanned(player), "the account must serve the 403 ban");
        helper.assertTrue(CloudTokenLedger.BAN_REASON_DISTILLATION.equals(ledger.banReason(player)),
                "the ban must carry the distillation reason");
        helper.assertTrue(!ledger.beginSession(player),
                "a 403-banned account is refused new cloud rounds (429 gate)");
        helper.assertTrue(ledger.suspicionOf(player) == DistillPlan.POST_BAN_SUSPICION,
                "the account keeps the post-ban carry-over");
        ledger.endSession(player); // no-op safety

        // The whole risk state survives the save/load round-trip.
        CompoundTag saved = ledger.save(new CompoundTag());
        CloudTokenLedger reloaded = new CloudTokenLedger(saved);
        helper.assertTrue(reloaded.isBanned(player) &&
                CloudTokenLedger.BAN_REASON_DISTILLATION.equals(reloaded.banReason(player)),
                "the 403 ban and its reason must survive a reload");
        helper.assertTrue(reloaded.suspicionOf(player) == DistillPlan.POST_BAN_SUSPICION,
                "the carry-over must survive a reload");
        reloaded.unban(player);
        helper.assertTrue(!reloaded.isBanned(player), "unban clears the 403");

        System.out.printf("[HC-068] ledger: suspicion/streak/cover + 403 trip + NBT round-trip OK%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. a live distilled round at the station + the credential rack //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH + "_03_station", timeoutTicks = 900)
    public static void stationDistillRoundAndCoverTraffic(GameTestHelper helper) {
        var parts = placeStation(helper, 1, 2, 1, false, GTValues.LV);
        ApiSatelliteStationMachine station = parts.station();
        primeStationEnergy(parts, helper, 20, 20, 860);
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
        UUID owner = UUID.randomUUID();

        helper.runAtTickTime(40, () -> {
            ensure(helper, parts);
            station.getCredentialSlot().setStackInSlot(0, boundCard(owner));
            // The distillation seed rides the controller's own input slot — a high-purity
            // dataset on the import BUS would be auto-sold before the round ever saw it (that
            // is the station's sell path working as designed).
            station.getInputSlot().setStackInSlot(0,
                    new ItemStack(TelemetryDomain.CHEMICAL.dataset().asItem()));
            parts.output().getInventory().setStackInSlot(0, ItemStack.EMPTY);
            ledger.claimWelcomeBonus(owner); // fund the rounds deterministically
            station.setDistillMode(true);
        });

        // The distilled round: billed, watermarked output of the consumed domain, suspicion up.
        helper.runAtTickTime(360, () -> {
            helper.assertTrue(ledger.suspicionOf(owner) == DistillPlan.suspicionAfter(0, 0),
                    "one distilled round must book the base suspicion, got " + ledger.suspicionOf(owner));
            helper.assertTrue(ledger.distillStreakOf(owner) == 1, "the streak counts the round");
            ItemStack output = parts.output().getInventory().getStackInSlot(0);
            helper.assertTrue(SyntheticDatasetItem.isWatermarked(output),
                    "a distilled cloud round must export the WATERMARKED synthetic dataset");
            helper.assertTrue(SyntheticDatasetItem.domain(output) == TelemetryDomain.CHEMICAL,
                    "the synthetic twin must carry the consumed dataset's domain");
            helper.assertTrue(!ledger.isBanned(owner), "one round must not trip the 403");
            // Switch back to the ordinary service and feed a clean dataset as cover traffic.
            station.getInputSlot().setStackInSlot(0,
                    new ItemStack(HyperClusterItems.CLEAN_DATASET.get()));
            parts.output().getInventory().setStackInSlot(0, ItemStack.EMPTY);
            station.setDistillMode(false);
        });

        helper.runAtTickTime(560, () -> {
            ItemStack output = parts.output().getInventory().getStackInSlot(0);
            helper.assertTrue(output.is(HyperClusterItems.HIGH_PURITY_MINING_DATASET.get()),
                    "an ordinary round must export the demo mining dataset again");
            helper.assertTrue(ledger.suspicionOf(owner) == 0,
                    "the cover round must wash the suspicion off, got " + ledger.suspicionOf(owner));
            System.out.printf("[HC-068] station: distilled round billed + watermarked twin + cover relief OK%n");
            helper.succeed();
        });
    }

    @GameTest(template = "hc_floor", batch = BATCH + "_03_station", timeoutTicks = 300)
    public static void credentialRackRotatesFromSuspicion(GameTestHelper helper) {
        var parts = placeStation(helper, 1, 2, 1, false, GTValues.LV);
        ApiSatelliteStationMachine station = parts.station();
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
        UUID suspicious = UUID.randomUUID();
        UUID clean = UUID.randomUUID();

        helper.runAtTickTime(40, () -> {
            ensure(helper, parts);
            ItemStack cardA = boundCard(suspicious);
            ItemStack cardB = boundCard(clean);
            station.getCredentialSlot().setStackInSlot(0, cardA);
            station.getCredentialSlot().setStackInSlot(1, cardB);
            // Pump the first account over the soft threshold (5 quick rounds: 2+3+4+5+6 = 20).
            for (int i = 0; i < 5; i++) {
                ledger.onDistillRound(suspicious);
            }
            helper.assertTrue(DistillPlan.shouldRotate(ledger.suspicionOf(suspicious)),
                    "the pump must reach the soft threshold");
            helper.assertTrue(station.accountOwner() != null &&
                    station.accountOwner().equals(suspicious),
                    "the station must start on the first card");
        });

        helper.runAtTickTime(80, () -> {
            // The station's own tick performs the rotation as soon as the active account is
            // suspicious — by now it must already be operating on the clean card, and a manual
            // rotation request finds nothing left to do.
            helper.assertTrue(station.accountOwner() != null &&
                    station.accountOwner().equals(clean),
                    "the station must have rotated to the clean card on its own, got " +
                            station.accountOwner());
            helper.assertTrue(station.getActiveCredentialIndex() == 1,
                    "the rack must have moved to the second slot");
            helper.assertTrue(!station.rotateCredentialIfNeeded(ledger),
                    "no further rotation while the active card is clean");
            System.out.printf("[HC-068] station: credential rack rotated to the clean card OK%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 4. the data tower's watermark wash //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_04_wash", timeoutTicks = 600)
    public static void towerWashRemovesWatermark(GameTestHelper helper) {
        var tower = DataWorkshopTests.placeTower(helper);
        DataWorkshopTests.ensureTowerFormed(tower.controller());
        DataWorkshopTests.primeTowerEnergy(tower, helper, 20, 20, 560);
        tower.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));

        helper.runAtTickTime(40, () -> {
            tower.importBus().getInventory().setStackInSlot(0,
                    SyntheticDatasetItem.watermarked(TelemetryDomain.MINING));
        });

        helper.runAtTickTime(340, () -> {
            ItemStack out = tower.exportBus().getInventory().getStackInSlot(0);
            helper.assertTrue(SyntheticDatasetItem.isDistilled(out),
                    "the wash must export the scrubbed synthetic dataset");
            helper.assertTrue(SyntheticDatasetItem.domain(out) == TelemetryDomain.MINING,
                    "the scrubbed twin must carry the watermarked input's domain");
            helper.assertTrue(!SyntheticDatasetItem.isWatermarked(out),
                    "the scrubbed twin must not be the watermarked item");
            helper.assertTrue(tower.importBus().getInventory().getStackInSlot(0).isEmpty(),
                    "the wash must consume the watermarked input");
            System.out.printf("[HC-068] tower: watermark wash stamps the domain twin OK%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 5. GRPO self-play in the pretraining cluster //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_05_grpo", timeoutTicks = 2700)
    public static void grpoSelfPlayReinforcesModule(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 14);
        var compute = placeLiquidRack(helper, 1, 1, 1);
        var cluster = TrainingTests.placeTensorCluster(helper, 8, 1, 1);
        var memoryA = dev.hypercluster.gametest.TopologyTests.placeVramRack(helper, 8, 1, 8);
        var memoryB = dev.hypercluster.gametest.TopologyTests.placeVramRack(helper, 8, 1, 12);
        for (var energy : new EnergyHatchPartMachine[] { compute.energyHatch(), cluster.energyHatch(),
                memoryA.energyHatch(), memoryB.energyHatch() }) {
            primeEnergyForTest(energy, helper, 20, 2680);
        }
        helper.runAtTickTime(40, () -> {
            ensureFormed(compute.controller());
            ensureFormed(memoryA.controller());
            ensureFormed(memoryB.controller());
            ensureFormed(cluster.controller());
            for (int slot = 0; slot < 4; slot++) {
                compute.controller().getBladeInventory().setStackInSlot(slot,
                        new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()));
                for (var rack : new dev.hypercluster.gametest.TopologyTests.VramParts[] { memoryA, memoryB }) {
                    rack.controller().getModuleSlot().setStackInSlot(slot,
                            new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
                }
            }
            compute.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));
            cluster.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));
            // The GRPO feedstock: an untrained mining Qwen module (level 0).
            ItemStack module = OpenWeightModuleItem.create(
                    new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()),
                    TrainingRating.DOMAIN_MINING, TrainingRating.PRECISION, 4, 1);
            cluster.inputBus().getInventory().setStackInSlot(0, module);
        });

        helper.runAtTickTime(140, () -> {
            TensorPretrainingClusterMachine machine = cluster.controller();
            helper.assertTrue(machine.isGrpoRound(), "an open-weight module must start a GRPO round");
            helper.assertTrue(machine.isRunning(),
                    "the GRPO round must run like any job, got " + machine.getState());
            helper.assertTrue(machine.getTotalTicks() == GrpoPlan.roundTicks(
                    dev.hypercluster.common.model.AIModels.QWEN_9187_PRO_MAX_ULTRA),
                    "the GRPO round must be sized by the model volume");
        });

        // One GRPO round on Qwen = 1200 ticks; check back well after that.
        helper.runAtTickTime(1900, () -> {
            TensorPretrainingClusterMachine machine = cluster.controller();
            helper.assertTrue(machine.getCompletedGrpoRounds() == 1,
                    "the self-play round must complete once, got " + machine.getCompletedGrpoRounds());
            ItemStack out = cluster.outputBus().getInventory().getStackInSlot(0);
            helper.assertTrue(OpenWeightModuleItem.grpo(out) == 1,
                    "the exported module must carry reinforcement level 1, got " +
                            OpenWeightModuleItem.grpo(out));
            helper.assertTrue(TrainingRating.DOMAIN_MINING.equals(OpenWeightModuleItem.domain(out)),
                    "the reinforced module must keep its training domain");

            // Feed a fully self-played module: the cluster refuses with GRPO_CAPPED.
            ItemStack capped = OpenWeightModuleItem.reinforce(
                    OpenWeightModuleItem.reinforce(OpenWeightModuleItem.reinforce(out)));
            helper.assertTrue(OpenWeightModuleItem.grpo(capped) == GrpoPlan.MAX_LEVEL,
                    "the test fixture must reach the cap");
            cluster.inputBus().getInventory().setStackInSlot(0, capped);
        });

        helper.runAtTickTime(2000, () -> {
            TensorPretrainingClusterMachine machine = cluster.controller();
            helper.assertTrue(machine.getState() == TensorPretrainingClusterMachine.RunState.GRPO_CAPPED,
                    "a capped module must refuse with GRPO_CAPPED, got " + machine.getState());
            System.out.printf("[HC-068] grpo: level 0 -> 1 persisted, cap refuses OK%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 6. the KV Cache loop at the MoE router //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_06_kv", timeoutTicks = 600)
    public static void routerExhalesKvCacheAndReloadsFaster(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 14);
        var memory = dev.hypercluster.gametest.TopologyTests.placeVramRack(helper, 1, 1, 1);
        // A resident model also needs a compute feed (pool CWU/t) before it will load.
        var compute = placeLiquidRack(helper, 1, 1, 8);
        MoE router = placeMoeRouter(helper, 8, 1, 1);
        primeEnergyForTest(memory.energyHatch(), helper, 20, 580);
        primeEnergyForTest(compute.energyHatch(), helper, 20, 580);
        primeEnergyForTest(router.energyHatch(), helper, 20, 580);

        helper.runAtTickTime(40, () -> {
            // The optional fluid hatches go in BEFORE the first formation: a formed multiblock
            // never re-scans its parts, so hatches bolted on afterwards would sit outside the
            // structure inside the synchronous test world.
            helper.setBlock(new BlockPos(8, 1, 3),
                    GTMachines.FLUID_EXPORT_HATCH[GTValues.LuV].getBlock().defaultBlockState());
            helper.setBlock(new BlockPos(12, 1, 3),
                    GTMachines.FLUID_IMPORT_HATCH[GTValues.LuV].getBlock().defaultBlockState());
            ensureFormed(memory.controller());
            ensureFormed(compute.controller());
            ensureFormed(router.controller());
            for (int slot = 0; slot < 4; slot++) {
                memory.controller().getModuleSlot().setStackInSlot(slot,
                        new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
                compute.controller().getBladeInventory().setStackInSlot(slot,
                        new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()));
            }
            compute.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));
            FluidHatchPartMachine exportHatch = (FluidHatchPartMachine) metaMachine(helper,
                    new BlockPos(8, 1, 3));
            FluidHatchPartMachine importHatch = (FluidHatchPartMachine) metaMachine(helper,
                    new BlockPos(12, 1, 3));
            importHatch.tank.setFluidInTank(0,
                    HyperClusterFluids.COMPRESSED_KV_CACHE.getFluid(8000));
            // Deploy the smallest model: a 16 TB Qwen cold start takes 32 ticks unboosted.
            router.controller().getModelSlot().setStackInSlot(0,
                    OpenWeightModuleItem.create(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()),
                            TrainingRating.DOMAIN_MINING, TrainingRating.PRECISION, 4, 1));
        });

        // At most 20 ticks have passed since deployment, less than the unboosted 32-tick load.
        helper.runAtTickTime(60, () -> {
            MoeRouterRackMachine machine = router.controller();
            helper.assertTrue(machine.getState() == MoeRouterRackMachine.State.ONLINE,
                    "the compressed reserve must shorten the cold start, got " + machine.getState() +
                            " progress " + machine.getLoadProgressTicks());
            FluidHatchPartMachine importHatch = (FluidHatchPartMachine) metaMachine(helper, new BlockPos(12, 1, 3));
            helper.assertTrue(importHatch.tank.getFluidInTank(0).getAmount() < 8000,
                    "the compressed reserve must be debited from the fluid input hatch");
        });

        // A resident model exhales hot KV Cache into the export hatch.
        helper.runAtTickTime(300, () -> {
            MoeRouterRackMachine machine = router.controller();
            FluidHatchPartMachine exportHatch = (FluidHatchPartMachine) metaMachine(helper,
                    new BlockPos(8, 1, 3));
            FluidStack stored = exportHatch.tank.getFluidInTank(0);
            helper.assertTrue(machine.getKvCacheExhaledMb() >= 200,
                    "a resident model must exhale into the export hatch, got " +
                            machine.getKvCacheExhaledMb() + " mB");
            helper.assertTrue(!stored.isEmpty() &&
                    stored.getFluid() == HyperClusterFluids.KV_CACHE_THERMAL.getFluid(),
                    "the export hatch must hold the hot KV Cache fluid");
            System.out.printf("[HC-068] kv: cold-start boost + %d mB exhaled OK%n",
                    machine.getKvCacheExhaledMb());
            helper.succeed();
        });
    }

    @GameTest(template = "hc_network_field", batch = BATCH + "_07_compression", timeoutTicks = 280)
    public static void contextCompressorRequiresOpticalCompute(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 1, 1, 6, 6);
        var rack = placeLiquidRack(helper, 2, 2, 2);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(3, 2, 9), new BlockPos(5, 4, 11))) {
            helper.setBlock(pos, GTBlocks.MACHINE_CASING_LuV.get().defaultBlockState());
        }

        BlockPos controllerPos = new BlockPos(4, 3, 9);
        BlockPos receiverPos = controllerPos.above();
        BlockPos energyPos = new BlockPos(3, 2, 9);
        BlockPos maintenancePos = new BlockPos(5, 2, 9);
        BlockPos inputPos = new BlockPos(3, 3, 9);
        BlockPos outputPos = new BlockPos(5, 3, 9);
        helper.setBlock(controllerPos, HyperClusterMachines.CONTEXT_COMPRESSOR.getBlock().defaultBlockState());
        helper.setBlock(receiverPos, GTResearchMachines.COMPUTATION_HATCH_RECEIVER.getBlock().defaultBlockState());
        helper.setBlock(energyPos, GTMachines.ENERGY_INPUT_HATCH[GTValues.LuV].getBlock().defaultBlockState());
        helper.setBlock(maintenancePos, GTMachines.MAINTENANCE_HATCH.getBlock().defaultBlockState());
        helper.setBlock(inputPos, GTMachines.FLUID_IMPORT_HATCH[GTValues.LuV].getBlock().defaultBlockState());
        helper.setBlock(outputPos, GTMachines.FLUID_EXPORT_HATCH[GTValues.LuV].getBlock().defaultBlockState());
        ((MaintenanceHatchPartMachine) metaMachine(helper, maintenancePos)).fixAllMaintenanceProblems();

        var compressor = (ContextCompressorMachine) metaMachine(helper, controllerPos);
        var input = (FluidHatchPartMachine) metaMachine(helper, inputPos);
        var output = (FluidHatchPartMachine) metaMachine(helper, outputPos);
        primeEnergyForTest((EnergyHatchPartMachine) metaMachine(helper, energyPos), helper, 20, 260);
        primeEnergyForTest(rack.energyHatch(), helper, 20, 260);

        helper.runAtTickTime(40, () -> {
            ensureFormed(compressor);
            ensureFormed(rack.controller());
            helper.assertTrue(compressor.isFormed(), "context compressor must form with standard LuV hatches");
            rack.controller().getBladeInventory().setStackInSlot(0,
                    new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()));
            rack.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));
            input.tank.setFluidInTank(0,
                    HyperClusterFluids.KV_CACHE_THERMAL.getFluid(KvCacheRating.COMPRESS_INPUT_MB));
        });
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(!compressor.getRecipeLogic().isWorking() &&
                    input.tank.getFluidInTank(0).getAmount() == KvCacheRating.COMPRESS_INPUT_MB,
                    "power and hot KV fluid alone must leave the recipe waiting for CWU/t");

            BlockPos sourcePipe = new BlockPos(4, 4, 5);
            BlockPos destinationPipe = receiverPos.north();
            TrainingTests.placeOpticalPipeRun(helper, sourcePipe, destinationPipe);
            TrainingTests.connectPipeToBlock(helper, sourcePipe, Direction.NORTH);
            TrainingTests.connectPipeToBlock(helper, destinationPipe, Direction.SOUTH);
        });
        helper.runAtTickTime(125, () -> helper.assertTrue(compressor.getRecipeLogic().isWorking(),
                "the native optical connection must start compression"));
        helper.runAtTickTime(240, () -> {
            FluidStack result = output.tank.getFluidInTank(0);
            helper.assertTrue(input.tank.getFluidInTank(0).isEmpty() &&
                    result.getFluid() == HyperClusterFluids.COMPRESSED_KV_CACHE.getFluid() &&
                    result.getAmount() == KvCacheRating.COMPRESS_OUTPUT_MB,
                    "one hot-fluid batch must yield exactly " + KvCacheRating.COMPRESS_OUTPUT_MB + " mB, got " +
                            result);
            helper.succeed();
        });
    }
}
