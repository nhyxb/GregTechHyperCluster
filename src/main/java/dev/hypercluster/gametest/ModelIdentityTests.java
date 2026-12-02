package dev.hypercluster.gametest;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.HyperClusterMachines;
import dev.hypercluster.common.data.QuantizePlan;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.MicroBurnerMachine;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.machine.training.TensorPretrainingClusterMachine;
import dev.hypercluster.common.machine.training.TrainingRating;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;

import java.util.Objects;

/**
 * 0.6.5 acceptance gametests: model identity, quantisation and real deployment.
 *
 * <ul>
 * <li>module NBT identity: a fresh export carries hc_model; a pre-0.6.5 module (no tag) resolves
 * to Qwen 9187 Pro-Max-Ultra;</li>
 * <li>per-model training: the circuit picks the model and scales ticks/CWU by its VRAM volume,
 * and the exported module carries the trained model id;</li>
 * <li>the micro burner clones a module: the clone inherits the template's whole identity;</li>
 * <li>the quantisation ladder: FP16 → INT8 (circuit #7) → INT4 (circuit #8), one-way, each step
 * half the VRAM, INT4 disables DeepThink;</li>
 * <li>the strict deployment: the router deploys exactly the slot module's model (no cycle
 * button), runs a VRAM-sized LOADING cold start before serving inference, and resets the
 * progress on power loss or a card swap.</li>
 * </ul>
 */
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
@net.minecraftforge.gametest.GameTestHolder(HyperCluster.MOD_ID)
public class ModelIdentityTests {

    public static final String BATCH = "hypercluster_065_model_identity";

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. module NBT identity + per-model training scale (pure contracts) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH, timeoutTicks = 100)
    public static void moduleIdentityAndTrainingScale(GameTestHelper helper) {
        // --- NBT identity contract ---
        ItemStack legacy = new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get());
        helper.assertTrue(
                OpenWeightModuleItem.modelId(legacy).equals(AIModels.QWEN_9187_PRO_MAX_ULTRA.id()),
                "a pre-0.6.5 module (no tag) must resolve to Qwen 9187 Pro-Max-Ultra, got " +
                        OpenWeightModuleItem.modelId(legacy));
        helper.assertTrue(OpenWeightModuleItem.QUANT_FP16.equals(OpenWeightModuleItem.quant(legacy)),
                "an untagged module must read as fp16");

        ItemStack glm = OpenWeightModuleItem.create(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()),
                "chemical", "fp16", 2, 1, AIModels.GLM_2333_FLASH.id().toString());
        helper.assertTrue(OpenWeightModuleItem.modelId(glm).equals(AIModels.GLM_2333_FLASH.id()),
                "a tagged module must carry its model id, got " + OpenWeightModuleItem.modelId(glm));
        helper.assertTrue(OpenWeightModuleItem.hasModelId(glm), "a tagged module must report hasModelId");

        // --- clone identity keeps the whole record ---
        ItemStack clone = OpenWeightModuleItem.cloneIdentity(glm,
                new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()));
        helper.assertTrue(OpenWeightModuleItem.modelId(clone).equals(OpenWeightModuleItem.modelId(glm)) &&
                OpenWeightModuleItem.domain(clone).equals("chemical") &&
                OpenWeightModuleItem.version(clone) == 2 && OpenWeightModuleItem.runs(clone) == 1,
                "a clone must inherit the template's whole identity");

        // --- per-model training scale (pure) ---
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(0) == AIModels.QWEN_9187_PRO_MAX_ULTRA &&
                TrainingRating.trainingModelOfCircuit(1) == AIModels.QWEN_9187_PRO_MAX_ULTRA,
                "circuit #1 (or none) must train Qwen, the pre-0.6.5 default");
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(2) == AIModels.DEEPSEEK_V6767_FLASH,
                "circuit #2 must train DeepSeek Flash");
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(3) == AIModels.DEEPSEEK_V6767_PRO,
                "circuit #3 must train DeepSeek Pro");
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(4) == AIModels.GLM_2333_FLASH,
                "circuit #4 must train GLM Flash");
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(5) == AIModels.GLM_2333_MAX,
                "circuit #5 must train GLM Max");
        helper.assertTrue(TrainingRating.trainingModelOfCircuit(6) == null,
                "an out-of-range circuit must refuse to start (no model)");

        // 体量差异化: ticks and CWU scale with VRAM (16 TB = baseline).
        helper.assertTrue(TrainingRating.scaledTrainingTicks(AIModels.QWEN_9187_PRO_MAX_ULTRA) ==
                TrainingRating.BASE_TRAINING_TICKS, "the 16 TB Qwen trains the base 2400 ticks");
        helper.assertTrue(TrainingRating.scaledTrainingTicks(AIModels.DEEPSEEK_V6767_PRO) ==
                4 * TrainingRating.BASE_TRAINING_TICKS,
                "the 64 TB Pro must train 4x the base ticks, got " +
                        TrainingRating.scaledTrainingTicks(AIModels.DEEPSEEK_V6767_PRO));
        helper.assertTrue(TrainingRating.scaledTrainingCWUt(AIModels.DEEPSEEK_V6767_FLASH) ==
                2 * TrainingRating.TRAINING_CWUT,
                "the 32 TB Flash must bill 2x the base CWU/t, got " +
                        TrainingRating.scaledTrainingCWUt(AIModels.DEEPSEEK_V6767_FLASH));

        // --- quantisation VRAM ladder (pure) ---
        AIModelDefinition qwen = AIModels.QWEN_9187_PRO_MAX_ULTRA;
        helper.assertTrue(qwen.vramForQuantized(0, false, OpenWeightModuleItem.QUANT_FP16) == 16,
                "fp16 keeps the nameplate VRAM");
        helper.assertTrue(qwen.vramForQuantized(0, false, OpenWeightModuleItem.QUANT_INT8) == 8,
                "INT8 must halve the VRAM");
        helper.assertTrue(qwen.vramForQuantized(0, false, OpenWeightModuleItem.QUANT_INT4) == 4,
                "INT4 must quarter the VRAM");
        // INT4 never reserves DeepThink VRAM even when the switch is on.
        AIModelDefinition pro = AIModels.DEEPSEEK_V6767_PRO;
        helper.assertTrue(pro.vramForQuantized(0, true, OpenWeightModuleItem.QUANT_INT4) == 16,
                "INT4 must disable DeepThink (64 TB / 4, no +16 TB reserve), got " +
                        pro.vramForQuantized(0, true, OpenWeightModuleItem.QUANT_INT4));
        helper.assertTrue(pro.vramForQuantized(0, true, OpenWeightModuleItem.QUANT_INT8) == 40,
                "INT8 keeps DeepThink: (64 + 16) / 2 = 40 TB, got " +
                        pro.vramForQuantized(0, true, OpenWeightModuleItem.QUANT_INT8));

        // --- the one-way ladder (pure) ---
        helper.assertTrue(OpenWeightModuleItem.QUANT_INT8.equals(
                QuantizePlan.nextLevel(OpenWeightModuleItem.QUANT_FP16)),
                "FP16 quantises down to INT8");
        helper.assertTrue(OpenWeightModuleItem.QUANT_INT4.equals(
                QuantizePlan.nextLevel(OpenWeightModuleItem.QUANT_INT8)),
                "INT8 quantises down to INT4");
        helper.assertTrue(QuantizePlan.nextLevel(OpenWeightModuleItem.QUANT_INT4) == null,
                "INT4 is the bottom of the ladder — never back up");

        // --- the LOADING cold-start size (pure) ---
        helper.assertTrue(MoeRouterRackMachine.loadTotalTicks(AIModels.QWEN_9187_PRO_MAX_ULTRA) == 32,
                "the 16 TB Qwen must cold-start in 32 ticks, got " +
                        MoeRouterRackMachine.loadTotalTicks(AIModels.QWEN_9187_PRO_MAX_ULTRA));
        helper.assertTrue(MoeRouterRackMachine.loadTotalTicks(AIModels.DEEPSEEK_V6767_PRO) == 128,
                "the 64 TB Pro must cold-start in 128 ticks, got " +
                        MoeRouterRackMachine.loadTotalTicks(AIModels.DEEPSEEK_V6767_PRO));
        helper.assertTrue(MoeRouterRackMachine.loadTotalTicks(null) ==
                MoeRouterRackMachine.MIN_LOAD_TICKS, "a null model falls back to the minimum bar");

        System.out.printf("[HC-065] identity+scale+quant+load pure contracts all hold%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. ghost circuit #1–#5: the UI's target model follows the circuit at idle, instantly //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH, timeoutTicks = 200)
    public static void ghostCircuitSelectsTargetModelAtIdle(GameTestHelper helper) {
        // Pure wiring first: the selection lives on the controller and reads both sources.
        var parts = TrainingTests.placeTensorCluster(helper, 1, 1, 1);
        TensorPretrainingClusterMachine cluster = parts.controller();
        TopologyTests.primeEnergyForTest(parts.energyHatch(), helper, 20, 200);

        helper.runAtTickTime(40, () -> {
            TopologyTests.ensureFormed(cluster);
            helper.assertTrue(cluster.isFormed(),
                    "the cluster must form (err=" + TopologyTests.multiblockError(cluster) + ")");
            // No circuit anywhere: the legacy default (Qwen) and the 96 TB gate.
            helper.assertTrue(cluster.selectedCircuitForTest() == 1,
                    "no circuit must default to #1, got " + cluster.selectedCircuitForTest());
            helper.assertTrue(cluster.getJobVram() ==
                    dev.hypercluster.common.machine.datacenter.VramRating.TRAINING_JOB_TB,
                    "the idle display must show the 96 TB Qwen gate, got " + cluster.getJobVram());

            // Ghost circuit #3 (DeepSeek Pro, 64 TB): the gate and the target model must follow
            // immediately at idle — no run needed, the UI reads the selection every refresh.
            parts.inputBus().getCircuitInventory().setStackInSlot(0, IntCircuitBehaviour.stack(3));
        });

        helper.runAtTickTime(80, () -> {
            // The bus circuit rides the GT ItemBusPartMachine's dedicated circuit slot, not the
            // main 4-slot inventory — read the configuration the bus actually reports.
            helper.assertTrue(
                    parts.inputBus().getCircuitInventory().getStackInSlot(0).isEmpty() ||
                            IntCircuitBehaviour.isIntegratedCircuit(
                                    parts.inputBus().getCircuitInventory().getStackInSlot(0)),
                    "the bus circuit slot must hold a real integrated circuit");
            helper.assertTrue(cluster.selectedCircuitForTest() == 3,
                    "the ghost circuit #3 must be read back, got " + cluster.selectedCircuitForTest());
            helper.assertTrue(cluster.getJobVram() == 4 *
                    dev.hypercluster.common.machine.datacenter.VramRating.TRAINING_JOB_TB,
                    "circuit #3 (DeepSeek Pro, 64 TB x6) must scale the job VRAM display to 384 TB, got " +
                            cluster.getJobVram());
            var model = TrainingRating.trainingModelOfCircuit(cluster.selectedCircuitForTest());
            helper.assertTrue(model == AIModels.DEEPSEEK_V6767_PRO,
                    "circuit #3 must target DeepSeek Pro, got " + model);
        });

        // Switching again (#5 = GLM Max, 48 TB) updates the idle display the same way.
        helper.runAtTickTime(100,
                () -> parts.inputBus().getCircuitInventory().setStackInSlot(0, IntCircuitBehaviour.stack(5)));
        helper.runAtTickTime(140, () -> {
            helper.assertTrue(cluster.selectedCircuitForTest() == 5,
                    "the ghost circuit #5 must be read back, got " + cluster.selectedCircuitForTest());
            helper.assertTrue(TrainingRating.trainingModelOfCircuit(cluster.selectedCircuitForTest()) ==
                    AIModels.GLM_2333_MAX, "circuit #5 must target GLM Max");
            // #1–#5 every step must resolve (the whole selector row works).
            for (int circuit = 1; circuit <= 5; circuit++) {
                helper.assertTrue(TrainingRating.trainingModelOfCircuit(circuit) != null,
                        "circuit #" + circuit + " must map to a real open model");
            }
            System.out.printf("[HC-065] ghost circuit: #3 -> DeepSeek Pro (384 TB job), #5 -> GLM Max; " +
                    "idle display follows instantly%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. the micro burner clones a module and the clone inherits the identity //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH, timeoutTicks = 900)
    public static void microBurnerClonesModuleIdentity(GameTestHelper helper) {
        BlockPos burnerPos = new BlockPos(2, 1, 2);
        helper.setBlock(burnerPos, HyperClusterMachines.HV_MICRO_BURNER.getBlock().defaultBlockState());
        MicroBurnerMachine burner = (MicroBurnerMachine) ((IMachineBlockEntity) Objects
                .requireNonNull(helper.getBlockEntity(burnerPos))).getMetaMachine();
        burner.energyContainer.addEnergy(burner.energyContainer.getEnergyCapacity());
        for (long t = 20; t <= 800; t += 20) {
            helper.runAtTickTime(t, () -> burner.energyContainer
                    .addEnergy(burner.energyContainer.getEnergyCapacity()));
        }

        // The template: a GLM-Flash module (circuit-4 identity) with a real training record.
        ItemStack template = OpenWeightModuleItem.create(
                new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()),
                "mining", "fp16", 3, 2, AIModels.GLM_2333_FLASH.id().toString());
        helper.runAtTickTime(10, () -> {
            burner.importItems.setStackInSlot(0, template.copy());
            burner.importItems.setStackInSlot(1, new ItemStack(HyperClusterItems.BLANK_CARRIER.get()));
        });

        helper.runAtTickTime(700, () -> {
            // The template stays (notConsumable) and a second module with the same identity
            // was minted.
            boolean templateKept = false;
            for (int slot = 0; slot < burner.importItems.getSlots(); slot++) {
                if (OpenWeightModuleItem.modelId(burner.importItems.getStackInSlot(slot))
                        .equals(AIModels.GLM_2333_FLASH.id())) {
                    templateKept = true;
                }
            }
            helper.assertTrue(templateKept, "the template module must stay in its slot");
            boolean cloned = false;
            for (int slot = 0; slot < burner.exportItems.getSlots(); slot++) {
                ItemStack out = burner.exportItems.getStackInSlot(slot);
                if (out.getItem() instanceof OpenWeightModuleItem &&
                        OpenWeightModuleItem.modelId(out).equals(AIModels.GLM_2333_FLASH.id()) &&
                        OpenWeightModuleItem.version(out) == 3 && OpenWeightModuleItem.runs(out) == 2 &&
                        "mining".equals(OpenWeightModuleItem.domain(out))) {
                    cloned = true;
                }
            }
            helper.assertTrue(cloned,
                    "the clone must carry the template's whole identity (model/domain/version/runs)");
            System.out.printf("[HC-065] burner clone: template kept, clone identity verified%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. strict deployment: the slot's weights decide, LOADING gates inference //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH, timeoutTicks = 1200)
    public static void routerDeploysSlotIdentityAndColdStarts(GameTestHelper helper) {
        TopologyTests.fillFloor(helper, 1, 0, 1, 14, 13);
        var parts = TopologyTests.placeMoeRouter(helper, 1, 1, 1);
        MoeRouterRackMachine router = parts.controller();
        BlockPos hardwarePos = new BlockPos(2, 2, 1);
        helper.setBlock(hardwarePos, HyperClusterMachines.DATACENTER_HARDWARE_HATCH.getBlock().defaultBlockState());
        TopologyTests.primeEnergyForTest(parts.energyHatch(), helper, 20, 240);
        var memory = TopologyTests.placeVramRack(helper, 10, 1, 1);
        TopologyTests.primeEnergyForTest(memory.energyHatch(), helper, 20, 1200);
        var compute = TopologyTests.placeLiquidRack(helper, 10, 1, 7);
        TopologyTests.primeEnergyForTest(compute.energyHatch(), helper, 20, 1200);

        // A GLM-Flash module: 24 TB — exactly one full IV rack would be short, so use LuV (64 TB).
        ItemStack glmModule = OpenWeightModuleItem.create(
                new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()),
                "mining", "fp16", 1, 1, AIModels.GLM_2333_FLASH.id().toString());
        helper.runAtTickTime(40, () -> {
            TopologyTests.ensureFormed(router);
            TopologyTests.ensureFormed(memory.controller());
            TopologyTests.ensureFormed(compute.controller());
            for (int i = 0; i < 4; i++) {
                compute.controller().getBladeInventory()
                        .setStackInSlot(i, new ItemStack(HyperClusterItems.LUV_LIQUID_BLADE.get()));
            }
            compute.fluidHatch().tank.setFluidInTank(0, GTMaterials.DistilledWater.getFluid(32000));
            for (int i = 0; i < 4; i++) {
                memory.controller().getModuleSlot()
                        .setStackInSlot(i, new ItemStack(HyperClusterItems.LUV_HBM_MODULE.get()));
            }
            var hardware = (dev.hypercluster.common.machine.datacenter.DatacenterHardwareHatchMachine) TopologyTests
                    .metaMachineForTest(helper, hardwarePos);
            var automation = helper.getBlockEntity(hardwarePos)
                    .getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                            hardware.getFrontFacing())
                    .orElseThrow(() -> new IllegalStateException("missing hardware port"));
            helper.assertTrue(automation.insertItem(0, glmModule, false).isEmpty(),
                    "the hatch must deploy the GLM module");
            // Strict identity: a GLM module deploys GLM — no cycle button to reach for.
            helper.assertTrue(router.modelInSlot() == AIModels.GLM_2333_FLASH,
                    "the slot module's identity must decide the deployment, got " + router.modelInSlot());
        });

        // Cold start: 24 TB = 48 ticks of LOADING before the model is resident. Deployment at
        // tick 40, bar done around tick 88, so by tick 90 the router must be ONLINE and serving.
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(router.getState() == MoeRouterRackMachine.State.LOADING,
                    "a fresh deployment must run the LOADING cold start, got " + router.getState());
            helper.assertTrue(!router.isInferenceOnline(),
                    "a LOADING router must not serve inference");
            helper.assertTrue(router.getLoadProgressTicks() > 0 &&
                    router.getLoadProgressTicks() <
                            MoeRouterRackMachine.loadTotalTicks(AIModels.GLM_2333_FLASH),
                    "the cold-start bar must be mid-run, got " + router.getLoadProgressTicks());
        });

        helper.runAtTickTime(240, () -> {
            helper.assertTrue(router.getState() == MoeRouterRackMachine.State.ONLINE,
                    "after the bar the model must be resident, got " + router.getState());
            helper.assertTrue(router.isInferenceOnline(),
                    "an ONLINE router must serve inference");
            helper.assertTrue(router.loadedModel() == AIModels.GLM_2333_FLASH,
                    "the resident model must be the slot module's identity");
            System.out.printf("[HC-065] router: strict identity GLM deployed, cold start done%n");
        });

        // Losing power resets the cold start: the next deployment pays the bar again.
        helper.runAtTickTime(260, () -> parts.energyHatch().energyContainer
                .removeEnergy(parts.energyHatch().energyContainer.getEnergyStored()));
        helper.runAtTickTime(320, () -> {
            helper.assertTrue(!router.isInferenceOnline(),
                    "an unpowered router must not serve inference");
            helper.assertTrue(router.getLoadProgressTicks() == 0,
                    "the power loss must reset the cold-start progress, got " +
                            router.getLoadProgressTicks());
            System.out.printf("[HC-065] router: power loss reset the cold start%n");
            helper.succeed();
        });
    }
}
