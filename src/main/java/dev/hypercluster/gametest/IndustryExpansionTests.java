package dev.hypercluster.gametest;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.HyperClusterMachines;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.machine.DomainTelemetryMachine;
import dev.hypercluster.common.machine.TelemetrySettlement;

import java.util.Objects;

/**
 * 0.6.6 acceptance: the telemetry chain spans four industrial domains.
 *
 * <p>
 * Mining (0.1) and chemical (0.2) are joined by <b>metallurgy</b> (electric blast furnace, alloy
 * blast smelter, vacuum freezer, arc furnace) and <b>assembly</b> (assembler, circuit assembler,
 * assembly line, laser engraver). Every domain owns the same five links, the generic telemetry
 * hatch books the new domains' logs through the host recipe type, and the four new single-block
 * demonstrators settle real batches into their domain's log buffer.
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(HyperCluster.MOD_ID)
public class IndustryExpansionTests {

    public static final String INDUSTRY_BATCH = "hypercluster_066_industry";

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. the four domains, their five links and their native hosts //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = INDUSTRY_BATCH, timeoutTicks = 100)
    public static void fourDomainsAndTheirHosts(GameTestHelper helper) {
        helper.assertTrue(TelemetryDomain.values().length == 4, "the chain must span four domains, got " +
                TelemetryDomain.values().length);
        for (TelemetryDomain domain : TelemetryDomain.values()) {
            helper.assertTrue(!domain.log().equals(net.minecraft.world.item.Items.AIR),
                    domain.id() + " telemetry log must be registered");
            helper.assertTrue(!domain.dataset().equals(net.minecraft.world.item.Items.AIR),
                    domain.id() + " high-purity dataset must be registered");
            helper.assertTrue(!domain.edgeChip().equals(net.minecraft.world.item.Items.AIR),
                    domain.id() + " edge chip must be registered");
            helper.assertTrue(!domain.alignedChip().equals(net.minecraft.world.item.Items.AIR),
                    domain.id() + " aligned edge chip must be registered");
            helper.assertTrue(!domain.loraCard().equals(net.minecraft.world.item.Items.AIR),
                    domain.id() + " LoRA card must be registered");
            helper.assertTrue(domain.log() != domain.dataset() && domain.dataset() != domain.edgeChip() &&
                    domain.edgeChip() != domain.alignedChip() && domain.alignedChip() != domain.loraCard(),
                    domain.id() + " links must all be distinct items");
            // Every link is recognised back to its domain.
            helper.assertTrue(TelemetryDomain.ofLog(new ItemStack(domain.log())) == domain &&
                    TelemetryDomain.ofDataset(new ItemStack(domain.dataset())) == domain &&
                    TelemetryDomain.ofEdgeChip(new ItemStack(domain.edgeChip())) == domain &&
                    TelemetryDomain.isAlignedChip(new ItemStack(domain.alignedChip())) &&
                    TelemetryDomain.ofLoraCard(new ItemStack(domain.loraCard())) == domain,
                    domain.id() + " items must resolve back to their domain");
        }
        helper.assertTrue(
                TelemetryDomain.isDataset(new ItemStack(HyperClusterItems.HIGH_PURITY_CHEMICAL_DATASET.get())) &&
                        !TelemetryDomain.isDataset(new ItemStack(HyperClusterItems.CLEAN_DATASET.get())),
                "only the high-purity datasets are domain datasets");

        // Native GT hosts: the chemistry/mining sets are unchanged, the two new sets are wired.
        helper.assertTrue("mining".equals(TelemetrySettlement.domainOf(GTRecipeTypes.ORE_WASHER_RECIPES)) &&
                "chemical".equals(TelemetrySettlement.domainOf(GTRecipeTypes.LARGE_CHEMICAL_RECIPES)),
                "the 0.1/0.2 host mapping must stay unchanged");
        helper.assertTrue("metallurgy".equals(TelemetrySettlement.domainOf(GTRecipeTypes.BLAST_RECIPES)),
                "the electric blast furnace is a metallurgy host");
        helper.assertTrue("metallurgy".equals(TelemetrySettlement.domainOf(GTRecipeTypes.VACUUM_RECIPES)),
                "the vacuum freezer is a metallurgy host");
        helper.assertTrue("metallurgy".equals(TelemetrySettlement.domainOf(GTRecipeTypes.ARC_FURNACE_RECIPES)),
                "the arc furnace is a metallurgy host");
        helper.assertTrue("assembly".equals(TelemetrySettlement.domainOf(GTRecipeTypes.ASSEMBLER_RECIPES)) &&
                "assembly".equals(TelemetrySettlement.domainOf(GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES)) &&
                "assembly".equals(TelemetrySettlement.domainOf(GTRecipeTypes.ASSEMBLY_LINE_RECIPES)) &&
                "assembly".equals(TelemetrySettlement.domainOf(GTRecipeTypes.LASER_ENGRAVER_RECIPES)),
                "assembler / circuit assembler / assembly line / laser engraver are assembly hosts");
        System.out.printf("[HC-066] domains: 4 x 5 links registered, native hosts mapped%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. the new scrub recipes are wired into the generic telemetry hatch and the inference hatch //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = INDUSTRY_BATCH, timeoutTicks = 100)
    public static void newDomainsWiredIntoHatches(GameTestHelper helper) {
        helper.assertTrue(TelemetrySettlement.logItemOf("metallurgy")
                .equals(HyperClusterItems.METALLURGY_TELEMETRY_LOG.get()), "metallurgy logs resolve");
        helper.assertTrue(TelemetrySettlement.logItemOf("assembly")
                .equals(HyperClusterItems.ASSEMBLY_TELEMETRY_LOG.get()), "assembly logs resolve");
        helper.assertTrue(TelemetrySettlement.logItemOf("nonsense") == null,
                "unknown domains must never log");
        // The inference hatch serves every domain's chips and every LoRA card.
        for (TelemetryDomain domain : new TelemetryDomain[] { TelemetryDomain.METALLURGY,
                TelemetryDomain.ASSEMBLY }) {
            helper.assertTrue(dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine.chipCapacity(
                    new ItemStack(domain.edgeChip())) > 0,
                    domain.id() + " edge chips must drive the inference hatch");
            helper.assertTrue(dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine.chipCapacity(
                    new ItemStack(domain.alignedChip())) >
                    dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine.chipCapacity(
                            new ItemStack(domain.edgeChip())),
                    domain.id() + " aligned chips must serve more CWU/t than ordinary chips");
        }
        // Both new scrub recipes carry the inference whitelist tag (the IV hatch boosts them).
        for (String path : new String[] { "data_scrubbing/scrub_metallurgy_telemetry_log",
                "data_scrubbing/scrub_assembly_telemetry_log" }) {
            var recipe = (com.gregtechceu.gtceu.api.recipe.GTRecipe) helper.getLevel().getRecipeManager()
                    .byKey(new ResourceLocation(HyperCluster.MOD_ID, path)).orElseThrow();
            helper.assertTrue(recipe.data.contains(
                    dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine.INFERENCE_BOOST_TAG),
                    path + " must be whitelisted for inference assist");
        }
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. the arc furnace demonstrator settles metallurgy telemetry //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = INDUSTRY_BATCH, timeoutTicks = 600)
    public static void arcFurnaceDemonstratorLogsMetallurgy(GameTestHelper helper) {
        helper.setBlock(new net.minecraft.core.BlockPos(2, 1, 2),
                HyperClusterMachines.EV_TELEMETRY_ARC_FURNACE.getBlock().defaultBlockState());
        var machine = (DomainTelemetryMachine) ((IMachineBlockEntity) Objects
                .requireNonNull(helper.getBlockEntity(new net.minecraft.core.BlockPos(2, 1, 2)))).getMetaMachine();
        helper.assertTrue(machine.domain() == TelemetryDomain.METALLURGY,
                "the arc furnace demonstrator is a metallurgy machine");
        // The mirrored vanilla batch: one glass block in, one tempered glass out (circuit #1).
        machine.getCircuitInventory().setStackInSlot(0,
                com.gregtechceu.gtceu.common.item.IntCircuitBehaviour.stack(1));
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.block, GTMaterials.Glass));
        primeEnergy(machine, helper, 20, 600);

        helper.runAtTickTime(500, () -> {
            helper.assertTrue(machine.getTelemetryBufferCount() >= 1,
                    "a settled metallurgy batch must deposit its log, got " + machine.getTelemetryBufferCount());
            ItemStack buffered = machine.getTelemetryBuffer().getStackInSlot(0);
            helper.assertTrue(buffered.is(HyperClusterItems.METALLURGY_TELEMETRY_LOG.get()),
                    "the buffer must hold metallurgy logs, got " + buffered);
            helper.assertTrue(machine.exportItems.getStackInSlot(0)
                    .is(com.gregtechceu.gtceu.common.data.GTBlocks.CASING_TEMPERED_GLASS.asStack().getItem()),
                    "the batch must really settle tempered glass");
            System.out.printf("[HC-066] arc furnace: %d metallurgy log(s) settled%n",
                    machine.getTelemetryBufferCount());
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 4. every new recipe of the two chains is registered //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = INDUSTRY_BATCH, timeoutTicks = 100)
    public static void industryRecipesRegistered(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        String[] expected = {
                "hypercluster:data_scrubbing/scrub_metallurgy_telemetry_log",
                "hypercluster:data_scrubbing/scrub_assembly_telemetry_log",
                "hypercluster:micro_burner/burn_metallurgy_edge_chip",
                "hypercluster:micro_burner/burn_assembly_edge_chip",
                "hypercluster:lora_engraving/engrave_metallurgy_lora_card",
                "hypercluster:lora_engraving/engrave_assembly_lora_card",
                "hypercluster:lora_engraving/merge_lora_cards",
                "hypercluster:red_team_testing/align_metallurgy_edge_chip",
                "hypercluster:red_team_testing/align_assembly_edge_chip",
                "hypercluster:telemetry_metallurgy/tempered_glass",
                "hypercluster:telemetry_metallurgy/tempered_glass_chip",
                "hypercluster:telemetry_metallurgy/tempered_glass_lora",
                "hypercluster:telemetry_metallurgy/tempered_glass_aligned",
                "hypercluster:telemetry_assembly/stable_titanium_casing",
                "hypercluster:telemetry_assembly/electronic_circuit_lv",
                "hypercluster:telemetry_assembly/engrave_ilc_silicon",
                "hypercluster:red_team_testing/cleanse_metallurgy_dataset",
                "hypercluster:red_team_testing/patch_mining_lora_card",
                "hypercluster:red_team_testing/certify_module_a",
                "hypercluster:red_team_testing/jailbreak_mining",
                "hypercluster:red_team_testing/jailbreak_mining_card",
        };
        for (String id : expected) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            helper.assertTrue(key != null, "invalid recipe id " + id);
            helper.assertTrue(manager.byKey(key).isPresent(), "missing registered recipe: " + id);
        }
        // The LoRA variant's listed chance is the rank-I figure the card scales at runtime.
        var lora = (com.gregtechceu.gtceu.api.recipe.GTRecipe) manager
                .byKey(new ResourceLocation(HyperCluster.MOD_ID, "telemetry_metallurgy/tempered_glass_lora"))
                .orElseThrow();
        double listed = chancedRatio(lora, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Silicon).getItem());
        helper.assertTrue(Math.abs(listed - 2.0 / 3.0) < 0.02,
                "the LoRA variant must list a 2/3 by-product chance, got " + listed + " contents=" +
                        describeOutputs(lora));
        System.out.printf("[HC-066] %d industry-chain recipes registered%n", expected.length);
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Helpers //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** Diagnostic dump of a recipe's item outputs: class, item id and chance range. */
    private static String describeOutputs(com.gregtechceu.gtceu.api.recipe.GTRecipe recipe) {
        StringBuilder text = new StringBuilder();
        for (var content : recipe.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
            text.append('[').append(content.content.getClass().getSimpleName()).append(':')
                    .append(content.content).append(' ').append(content.chance).append('/')
                    .append(content.maxChance).append("] ");
        }
        return text.toString();
    }

    /** The chance fraction (0..1) of a recipe's chanced output of {@code item}. */
    private static double chancedRatio(com.gregtechceu.gtceu.api.recipe.GTRecipe recipe,
                                       net.minecraft.world.item.Item item) {
        for (var content : recipe.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
            // Contents are Ingredients after GT's JSON round-trip; test against a representative stack.
            var ingredient = com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP
                    .of(content.content);
            if (ingredient != null && ingredient.test(new ItemStack(item)) &&
                    content.chance < content.maxChance) {
                return content.chance / (double) content.maxChance;
            }
        }
        return 0.0;
    }

    private static void primeEnergy(SimpleTieredMachine machine, GameTestHelper helper, long first, long last) {
        machine.energyContainer.addEnergy(machine.energyContainer.getEnergyCapacity());
        for (long tick = first; tick <= last; tick += 20) {
            helper.runAtTickTime(tick,
                    () -> machine.energyContainer.addEnergy(machine.energyContainer.getEnergyCapacity()));
        }
    }
}
