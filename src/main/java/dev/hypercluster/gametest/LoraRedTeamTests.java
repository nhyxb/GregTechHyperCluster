package dev.hypercluster.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.cloud.CloudPricing;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.cloud.JailbreakPlan;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HighPurityDatasetItem;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.datacenter.VramRating;
import dev.hypercluster.common.machine.logic.ScrubbingRecipeLogic;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.machine.training.TrainingRating;
import dev.hypercluster.common.model.AIModelDefinition.Family;
import dev.hypercluster.common.model.AIModels;

import java.util.List;
import java.util.UUID;

/**
 * 0.6.6 acceptance: the LoRA bay's family / rank / merge contracts, poisoned samples and
 * backdoors, the red-team certification price ladder and the 429 ban cooldown.
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(HyperCluster.MOD_ID)
public class LoraRedTeamTests {

    public static final String BATCH = "hypercluster_066_lora";

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. the LoRA card's whole contract is pure and GameTest-assertable //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH, timeoutTicks = 100)
    public static void loraCardContracts(GameTestHelper helper) {
        ItemStack legacy = new ItemStack(HyperClusterItems.MINING_LORA_CARD.get());
        // A pre-0.6.6 card has no tags: it is a rank-I Qwen mining card, exactly as before.
        helper.assertTrue(LoraCardItem.family(legacy) == Family.QWEN, "an untagged card is Qwen");
        helper.assertTrue(LoraCardItem.rank(legacy) == LoraCardItem.RANK_LOW, "an untagged card is rank I");
        helper.assertTrue(LoraCardItem.domains(legacy).equals(List.of("mining")),
                "an untagged mining card covers mining, got " + LoraCardItem.domains(legacy));
        helper.assertTrue(LoraCardItem.vramTerabytes(legacy, 4) == 4, "a rank-I card reserves its base 4 TB");
        helper.assertTrue(LoraCardItem.chancePercent(legacy) == 200, "a rank-I card doubles the by-product");

        // Family binding: a card only answers for its own family.
        helper.assertTrue(LoraCardItem.matchesFamily(legacy, Family.QWEN), "a Qwen card takes a Qwen model");
        helper.assertTrue(!LoraCardItem.matchesFamily(legacy, Family.DEEPSEEK),
                "a Qwen card must not take a DeepSeek model");

        // Rank: higher ranks pay in VRAM and earn in by-products.
        ItemStack high = LoraCardItem.stamp(legacy, Family.DEEPSEEK, LoraCardItem.RANK_HIGH,
                List.of("metallurgy"), false);
        helper.assertTrue(LoraCardItem.rank(high) == LoraCardItem.RANK_HIGH, "rank III round-trips");
        helper.assertTrue(LoraCardItem.covers(high, "metallurgy") && !LoraCardItem.covers(high, "mining"),
                "a metallurgy card only covers metallurgy");
        helper.assertTrue(LoraCardItem.vramTerabytes(high, 4) == 8, "rank III reserves twice the base, got " +
                LoraCardItem.vramTerabytes(high, 4));
        helper.assertTrue(LoraCardItem.chancePercent(high) == 400, "rank III quadruples the by-product");
        helper.assertTrue(LoraCardItem.relativeChancePercent(high) == 200,
                "rank III scales a listed chance by 200%");

        // Merge: same family + same rank + different domains, one slot, discounted bonus and VRAM.
        ItemStack chemical = LoraCardItem.stamp(new ItemStack(HyperClusterItems.CHEMICAL_LORA_CARD.get()),
                Family.DEEPSEEK, LoraCardItem.RANK_LOW, List.of("chemical"), false);
        ItemStack merged = LoraCardItem.merge(LoraCardItem.stamp(legacy, Family.DEEPSEEK, LoraCardItem.RANK_LOW,
                List.of("mining"), false), chemical);
        helper.assertTrue(!merged.isEmpty() && merged.is(HyperClusterItems.MERGED_LORA_CARD.get()),
                "two same-family, same-rank, different-domain cards must merge");
        helper.assertTrue(LoraCardItem.domains(merged).equals(List.of("mining", "chemical")),
                "the merged card covers both domains, got " + LoraCardItem.domains(merged));
        helper.assertTrue(LoraCardItem.chancePercent(merged) == 175,
                "a merged card keeps 75% of the rank bonus, got " + LoraCardItem.chancePercent(merged));
        helper.assertTrue(LoraCardItem.vramTerabytes(merged, 4) == 6,
                "a merged two-domain card costs 75% of two cards, got " + LoraCardItem.vramTerabytes(merged, 4));
        helper.assertTrue(LoraCardItem.merge(legacy, chemical).isEmpty(),
                "cards of different families must not merge");
        ItemStack midAssembly = LoraCardItem.stamp(new ItemStack(HyperClusterItems.ASSEMBLY_LORA_CARD.get()),
                Family.QWEN, LoraCardItem.RANK_MID, List.of("assembly"), false);
        helper.assertTrue(LoraCardItem.merge(legacy, midAssembly).isEmpty(),
                "a rank-I and a rank-II card must not merge");
        ItemStack sameDomain = LoraCardItem.stamp(new ItemStack(HyperClusterItems.MINING_LORA_CARD.get()),
                Family.QWEN, LoraCardItem.RANK_LOW, List.of("mining"), false);
        helper.assertTrue(LoraCardItem.merge(legacy, sameDomain).isEmpty(),
                "the same domain twice must not merge");
        ItemStack assemblyLow = LoraCardItem.stamp(new ItemStack(HyperClusterItems.ASSEMBLY_LORA_CARD.get()),
                Family.QWEN, LoraCardItem.RANK_LOW, List.of("assembly"), false);
        helper.assertTrue(!LoraCardItem.merge(legacy, assemblyLow).isEmpty(),
                "same family, same rank, different domains must merge regardless of the cards' items");

        // Backdoor: weaker bonus, extra draw, and the red-team patch removes it.
        ItemStack poisoned = LoraCardItem.stamp(legacy, Family.QWEN, LoraCardItem.RANK_LOW, List.of("mining"), true);
        helper.assertTrue(LoraCardItem.hasBackdoor(poisoned), "a poisoned engraving carries the backdoor");
        helper.assertTrue(LoraCardItem.chancePercent(poisoned) == 150,
                "a backdoored card keeps half its bonus, got " + LoraCardItem.chancePercent(poisoned));
        helper.assertTrue(LoraCardItem.backdoorEUt(poisoned) == LoraCardItem.BACKDOOR_EU_T,
                "a backdoored card leaks extra power");
        helper.assertTrue(LoraCardItem.vramTerabytes(poisoned, 4) == 4, "the backdoor costs no extra VRAM");
        ItemStack patched = LoraCardItem.patched(poisoned);
        helper.assertTrue(!LoraCardItem.hasBackdoor(patched) && LoraCardItem.chancePercent(patched) == 200,
                "a red-team patch restores the full bonus");
        helper.assertTrue(LoraCardItem.backdoorEUt(patched) == 0, "a patched card leaks nothing");

        // Encode / decode is the persisted batch contract.
        ItemStack decoded = LoraCardItem.decode(LoraCardItem.encode(high));
        helper.assertTrue(decoded.is(high.getItem()) && LoraCardItem.family(decoded) == Family.DEEPSEEK &&
                LoraCardItem.rank(decoded) == LoraCardItem.RANK_HIGH &&
                LoraCardItem.domains(decoded).equals(List.of("metallurgy")),
                "encode/decode must round-trip the whole contract");
        helper.assertTrue(LoraCardItem.decode("").isEmpty() && LoraCardItem.decode("garbage").isEmpty(),
                "a malformed contract decodes to empty");
        System.out.printf("[HC-066] LoRA: family / rank / merge / backdoor contracts asserted%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. the router only lets a model's own family ride on it //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH, timeoutTicks = 500)
    public static void routerBindsLoraFamilies(GameTestHelper helper) {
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
            // DeepSeek Flash (32 TB, two LoRA slots of 4 TB) is the deployment under test.
            router.controller().getModelSlot().setStackInSlot(0, module(AIModels.DEEPSEEK_V6767_FLASH));
            // A legacy Qwen card and a DeepSeek card share the slots.
            router.controller().getLoraSlot().setStackInSlot(0,
                    new ItemStack(HyperClusterItems.MINING_LORA_CARD.get()));
            router.controller().getLoraSlot().setStackInSlot(1, LoraCardItem.stamp(
                    new ItemStack(HyperClusterItems.METALLURGY_LORA_CARD.get()), Family.DEEPSEEK,
                    LoraCardItem.RANK_LOW, List.of("metallurgy"), false));
        });

        helper.runAtTickTime(140, () -> {
            MoeRouterRackMachine machine = router.controller();
            helper.assertTrue(machine.getLoraCount() == 1,
                    "only the DeepSeek card may ride on a DeepSeek model, got " + machine.getLoraCount());
            helper.assertTrue(machine.getInertLoraCount() == 1,
                    "the Qwen card must sit idle, got " + machine.getInertLoraCount());
            helper.assertTrue(machine.requiredTerabytes() == 32 + 4,
                    "32 TB of weights + one 4 TB card, got " + machine.requiredTerabytes());
            helper.assertTrue(machine.reservedTerabytes() == 36,
                    "the reservation follows the effective cards only, got " + machine.reservedTerabytes());
            System.out.printf("[HC-066] router: %d effective / %d foreign-family LoRA(s), %d TB reserved%n",
                    machine.getLoraCount(), machine.getInertLoraCount(), machine.reservedTerabytes());
        });

        // Swapping the deployment to Qwen flips which card is effective — the legacy card is Qwen.
        helper.runAtTickTime(180, () -> router.controller().getModelSlot().setStackInSlot(0,
                module(AIModels.QWEN_9187_PRO_MAX_ULTRA)));
        helper.runAtTickTime(280, () -> {
            MoeRouterRackMachine machine = router.controller();
            helper.assertTrue(machine.getLoraCount() == 1 && machine.getInertLoraCount() == 1,
                    "a Qwen model takes the legacy card and leaves the DeepSeek card idle, got " +
                            machine.getLoraCount() + " / " + machine.getInertLoraCount());
            helper.assertTrue(machine.requiredTerabytes() == 16 + 4,
                    "Qwen 16 TB + the 4 TB legacy card, got " + machine.requiredTerabytes());
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. poisoned samples travel from the scrubber into the card //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH, timeoutTicks = 100)
    public static void poisonTravelsFromDatasetToCard(GameTestHelper helper) {
        ItemStack clean = new ItemStack(HyperClusterItems.HIGH_PURITY_METALLURGY_DATASET.get());
        ItemStack poisoned = HighPurityDatasetItem.poisoned(clean);
        helper.assertTrue(!HighPurityDatasetItem.isPoisoned(clean) &&
                HighPurityDatasetItem.isPoisoned(poisoned), "the poison flag is a dataset tag");
        helper.assertTrue(HighPurityDatasetItem.isPoisoned(poisoned) && poisoned.getCount() == 1,
                "a poisoned dataset does not stack with clean ones");
        helper.assertTrue(!HighPurityDatasetItem.isPoisoned(HighPurityDatasetItem.cleaned(poisoned)) &&
                !HighPurityDatasetItem.cleaned(poisoned).hasTag(),
                "cleansing removes the tag entirely, so the dataset stacks with clean ones again");

        // The scrubber's output is exactly the clean recipe with the dataset swapped for its twin.
        var recipe = (com.gregtechceu.gtceu.api.recipe.GTRecipe) helper.getLevel().getRecipeManager()
                .byKey(new net.minecraft.resources.ResourceLocation(HyperCluster.MOD_ID,
                        "data_scrubbing/scrub_metallurgy_telemetry_log"))
                .orElseThrow();
        helper.assertTrue(ScrubbingRecipeLogic.isScrubRecipe(recipe), "the metallurgy scrub is a scrub recipe");
        var flagged = ScrubbingRecipeLogic.withPoisonedDataset(recipe);
        boolean poisonedOutput = flagged.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP).stream()
                .anyMatch(content -> HighPurityDatasetItem.isPoisoned(
                        ScrubbingRecipeLogic.outputStack(content)));
        boolean cleanOutput = recipe.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP).stream()
                .anyMatch(content -> {
                    ItemStack stack = ScrubbingRecipeLogic.outputStack(content);
                    return stack.is(TelemetryDomain.METALLURGY.dataset()) &&
                            !HighPurityDatasetItem.isPoisoned(stack);
                });
        helper.assertTrue(poisonedOutput,
                "the flagged batch must export a poisoned dataset; recipe outputs=" + flagged.outputs.keySet() +
                        " contents=" + java.util.Arrays.toString(
                                flagged.getOutputContents(
                                        com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP).toArray()
                                        .clone()));
        helper.assertTrue(cleanOutput, "the base recipe itself must stay clean (never mutated)");
        // The flagged content must be an Ingredient: GT's item capability casts contents on
        // settlement (ItemRecipeCapability.copyInner), so a raw ItemStack would crash the tower.
        for (var content : flagged.getOutputContents(
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
            Object raw = content.content;
            helper.assertTrue(raw instanceof net.minecraft.world.item.crafting.Ingredient,
                    "recipe item contents must be Ingredients, got " + raw.getClass().getSimpleName());
        }
        helper.assertTrue(ScrubbingRecipeLogic.POISON_ONE_IN == 8,
                "the documented poison rate is one batch in eight");
        System.out.printf("[HC-066] poison: dataset flag -> card backdoor path asserted%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3b. a poisoned batch really settles in the tower (content-shape regression) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH, timeoutTicks = 1200)
    public static void poisonedBatchSettlesWithoutCrashing(GameTestHelper helper) {
        // Pin the roll to "always poison" for the two batches, then restore the contract early so
        // a failed assertion can never leak the pinned rate into later tests of this JVM.
        DataWorkshopTests.TowerParts parts = DataWorkshopTests.placeTower(helper);
        ScrubbingRecipeLogic towerLogic = (ScrubbingRecipeLogic) parts.controller().recipeLogic;
        towerLogic.setPoisonOneIn(1);
        helper.runAtTickTime(700, () -> towerLogic.setPoisonOneIn(ScrubbingRecipeLogic.POISON_ONE_IN));

        DataWorkshopTests.primeTowerEnergy(parts, helper, 40, 20, 1100);
        helper.runAtTickTime(60, () -> {
            DataWorkshopTests.ensureTowerFormed(parts.controller());
            helper.assertTrue(parts.controller().isFormed(),
                    "the tower must form (err=" + TopologyTests.multiblockError(parts.controller()) + ")");
        });
        parts.importBus().getInventory().setStackInSlot(0,
                new ItemStack(HyperClusterItems.MINING_TELEMETRY_LOG.get(), 2));
        parts.fluidHatch().tank.setFluidInTank(0,
                com.gregtechceu.gtceu.common.data.GTMaterials.DistilledWater.getFluid(2000));

        helper.runAtTickTime(1100, () -> {
            helper.assertTrue(towerLogic.poisonOneIn() == ScrubbingRecipeLogic.POISON_ONE_IN,
                    "the poison rate must be restored after the pinned window");
            int poisoned = 0;
            int clean = 0;
            var inventory = parts.exportBus().getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (stack.is(TelemetryDomain.MINING.dataset())) {
                    if (HighPurityDatasetItem.isPoisoned(stack)) {
                        poisoned += stack.getCount();
                    } else {
                        clean += stack.getCount();
                    }
                }
            }
            helper.assertTrue(poisoned >= 1,
                    "a pinned poisoned batch must land a flagged dataset, got poisoned=" + poisoned +
                            " clean=" + clean);
            System.out.printf("[HC-066] poisoned tower batch settled: poisoned=%d clean=%d%n", poisoned, clean);
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 4. certification raises the unit price; a jailbreak round can ban the account //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_floor", batch = BATCH, timeoutTicks = 100)
    public static void certificationAndBanCooldown(GameTestHelper helper) {
        // The price ladder: none < C < B < A, for both compute outsourcing and API serving.
        helper.assertTrue(CloudPricing.certificationMultiplier(OpenWeightModuleItem.CERT_NONE) == 1.0 &&
                CloudPricing.certificationMultiplier(OpenWeightModuleItem.CERT_C) == CloudPricing.CERT_C_MULTIPLIER &&
                CloudPricing.certificationMultiplier(OpenWeightModuleItem.CERT_B) == CloudPricing.CERT_B_MULTIPLIER &&
                CloudPricing.certificationMultiplier(OpenWeightModuleItem.CERT_A) == CloudPricing.CERT_A_MULTIPLIER,
                "the A/B/C certification multipliers must be the documented ladder");
        helper.assertTrue(CloudPricing.apiTokensPerTick(OpenWeightModuleItem.CERT_A) ==
                Math.round(CloudPricing.API_TOKENS_PER_TICK * CloudPricing.CERT_A_MULTIPLIER),
                "an A-certified model earns the top API price");
        helper.assertTrue(TrainingRating.offloadTokensPerTick(8, 1.2, OpenWeightModuleItem.CERT_A) >
                TrainingRating.offloadTokensPerTick(8, 1.2, OpenWeightModuleItem.CERT_NONE),
                "the same silicon pays more when the model is certified");
        ItemStack module = new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get());
        helper.assertTrue(OpenWeightModuleItem.cert(module) == OpenWeightModuleItem.CERT_NONE,
                "an uncertified module starts at none");
        ItemStack certified = OpenWeightModuleItem.certify(module, OpenWeightModuleItem.CERT_B);
        helper.assertTrue(OpenWeightModuleItem.cert(certified) == OpenWeightModuleItem.CERT_B,
                "certification is stamped on the module");
        helper.assertTrue(OpenWeightModuleItem.cert(OpenWeightModuleItem.certify(certified,
                OpenWeightModuleItem.CERT_C)) == OpenWeightModuleItem.CERT_B,
                "certification never downgrades");

        // Station intake: every domain's dataset plus the jailbreak-mining intel is bought.
        for (TelemetryDomain domain : TelemetryDomain.values()) {
            helper.assertTrue(CloudPricing.salePrice(new ItemStack(domain.dataset())) > 0,
                    domain.id() + " datasets must sell at a station");
        }
        helper.assertTrue(CloudPricing.salePrice(new ItemStack(HyperClusterItems.JAILBREAK_FRAGMENT.get())) >
                CloudPricing.salePrice(new ItemStack(HyperClusterItems.CLOSED_SOURCE_CLUE.get())) &&
                CloudPricing.salePrice(new ItemStack(HyperClusterItems.CLOSED_SOURCE_CLUE.get())) > 0,
                "a fragment is worth more than a clue, and both are bought");

        // The ban cooldown: persisted, blocks sessions, lifted only by the ledger.
        UUID owner = UUID.randomUUID();
        CloudTokenLedger ledger = new CloudTokenLedger(new CompoundTag());
        ledger.claimWelcomeBonus(owner);
        helper.assertTrue(!ledger.isBanned(owner), "a fresh account is not banned");
        ledger.banFor(owner, JailbreakPlan.BAN_TICKS);
        helper.assertTrue(ledger.isBanned(owner) && ledger.banRemainingTicks(owner) > 0,
                "a tripped jailbreak round bans the account");
        helper.assertTrue(!ledger.beginSession(owner), "a banned account is refused new cloud rounds (429)");
        CompoundTag saved = ledger.save(new CompoundTag());
        CloudTokenLedger reloaded = new CloudTokenLedger(saved);
        helper.assertTrue(reloaded.isBanned(owner), "the ban must survive a save/reload");
        reloaded.unban(owner);
        helper.assertTrue(!reloaded.isBanned(owner) && reloaded.beginSession(owner),
                "lifting the ban restores sessions");

        // Jailbreak contract: a patch card pays more and trips more often; the dice are pin-able.
        helper.assertTrue(JailbreakPlan.price(false) == JailbreakPlan.ROUND_PRICE &&
                JailbreakPlan.price(true) == JailbreakPlan.CARD_ROUND_PRICE,
                "a jailbreak patch card makes the round dearer");
        helper.assertTrue(JailbreakPlan.banOneIn(true) < JailbreakPlan.banOneIn(false),
                "the patched round digs harder and trips the detector sooner");
        try {
            JailbreakPlan.setBanOneInForTest(1);
            helper.assertTrue(JailbreakPlan.rollsBan(false, 0), "a pinned denominator of 1 always trips");
            JailbreakPlan.setBanOneInForTest(0);
            helper.assertTrue(!JailbreakPlan.rollsBan(false, 0), "a pinned denominator of 0 never trips");
        } finally {
            JailbreakPlan.setBanOneInForTest(-1);
        }
        helper.assertTrue(JailbreakPlan.banOneIn(false) == JailbreakPlan.BAN_ONE_IN,
                "the contract values are restored after the test");
        System.out.printf("[HC-066] cert ladder + 429 ban cooldown asserted%n");
        helper.succeed();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Helpers //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    private static ItemStack module(dev.hypercluster.common.model.AIModelDefinition model) {
        return OpenWeightModuleItem.create(new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()), "mining",
                TrainingRating.PRECISION, 1, 1, model.id().toString());
    }
}
