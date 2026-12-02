package dev.hypercluster.gametest;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.OpticalComputationHatchMachine;

import com.lowdragmc.lowdraglib.gui.util.ClickData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.cloud.CloudConfigs;
import dev.hypercluster.common.cloud.CloudModels;
import dev.hypercluster.common.cloud.CloudPricing;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.data.HyperClusterMachines;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.TokenCreditCardItem;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.cloud.ApiSatelliteStationMachine;
import dev.hypercluster.common.machine.cloud.HybridCloudInference;
import dev.hypercluster.common.machine.datacenter.IndustrialInference;
import dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine;
import dev.hypercluster.common.model.AIModels;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 0.6.7 acceptance gametests: the satellite station's card actions and the hybrid cloud inference
 * bridge.
 *
 * <p>
 * <b>Isolation.</b> The Token ledger is per-save global state, so every test runs in its own
 * singleton batch with its own fresh account UUID — balances, sessions, bans and cache pointers can
 * never bleed between cases.
 *
 * <ul>
 * <li>the station's deposit / withdraw write the mutated Token card back into its slot and mark the
 * block entity dirty, so the value survives a save/load round trip (0.6.6 lost it);</li>
 * <li>a replayed click may only run on the server — {@link MachineUi#runOnServer} is the shared
 * gate, and a stale card action on a machine without an account is a no-op instead of a crash;</li>
 * <li>a hatch reaches a station over a <b>physical fiber cable</b> (computation transmission hatch
 * → optical pipe run → inference receiver), resolves the uplink and reports it;</li>
 * <li>the model's own traits decide: retired / banned / 429 / morally refusing (jailbreak card
 * unlocks it) / insufficient funds;</li>
 * <li>a hybrid batch is priced by the station pipeline (tier × prompt cache × batch × altitude)
 * times the model's weather attenuation, pre-deducted as one order, settled when its coverage is
 * consumed and pro-rata refunded when the recipe stops early;</li>
 * <li>a refused batch is absorbed by the station's local fallback gateway (降级兜底).</li>
 * </ul>
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(HyperCluster.MOD_ID)
public class HybridCloudTests {

    private static final String BATCH = "hypercluster_067_hybrid";

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 1. the station's card actions: write-back, persistence, guard, idempotency //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_01_card", timeoutTicks = 200)
    public static void cardActionsWriteBackAndPersist(GameTestHelper helper) {
        var parts = CloudServiceTests.placeStation(helper, 1, 2, 1, false, 1);
        helper.runAtTickTime(20, () -> {
            CloudServiceTests.ensure(helper, parts);
            helper.assertTrue(parts.station().isFormed(), "the station must form for the card test");
            UUID owner = UUID.randomUUID();
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            ledger.claimWelcomeBonus(owner);
            parts.station().getCredentialSlot().setStackInSlot(0, boundCard(owner));

            // Deposit: the card's whole value moves into the account and the card is zeroed in the
            // slot — not only in the ItemStack instance the method happened to hold.
            ItemStack card = new ItemStack(HyperClusterItems.TOKEN_CREDIT_CARD.get());
            TokenCreditCardItem.setValue(card, 500_000L);
            parts.station().getCardSlot().setStackInSlot(0, card);
            long before = ledger.balance(owner);
            parts.station().depositCard();
            helper.assertTrue(ledger.balance(owner) == before + 500_000L,
                    "deposit must credit the card value, balance=" + ledger.balance(owner));
            helper.assertTrue(TokenCreditCardItem.value(parts.station().getCardSlot().getStackInSlot(0)) == 0,
                    "the deposited card must be empty in its slot");

            // The write-back must be persisted: a save/load round trip may not resurrect the value.
            BlockEntity be = helper.getBlockEntity(parts.controllerPos());
            CompoundTag saved = be.saveWithFullMetadata();
            be.load(saved);
            helper.assertTrue(TokenCreditCardItem.value(parts.station().getCardSlot().getStackInSlot(0)) == 0,
                    "a reload must not bring the deposited Tokens back onto the card");
            helper.assertTrue(ledger.balance(owner) == before + 500_000L,
                    "a reload must not credit the deposit twice");

            // Withdraw: the whole balance lands on the card, and the new value persists too.
            parts.station().withdrawToCard();
            long onCard = TokenCreditCardItem.value(parts.station().getCardSlot().getStackInSlot(0));
            helper.assertTrue(ledger.balance(owner) == 0,
                    "withdraw must empty the account, balance=" + ledger.balance(owner));
            helper.assertTrue(onCard == before + 500_000L,
                    "the card must carry the whole balance, got " + onCard);
            CompoundTag withdrawn = be.saveWithFullMetadata();
            be.load(withdrawn);
            helper.assertTrue(TokenCreditCardItem.value(parts.station().getCardSlot().getStackInSlot(0)) == onCard,
                    "the withdrawn value must survive a reload");

            // The round trip closes exactly: depositing the withdrawn card restores the account and
            // empties the card again — no Tokens are created and none are lost.
            parts.station().depositCard();
            helper.assertTrue(ledger.balance(owner) == onCard,
                    "re-depositing the card must restore the account, balance=" + ledger.balance(owner));
            helper.assertTrue(TokenCreditCardItem.value(parts.station().getCardSlot().getStackInSlot(0)) == 0,
                    "the round-tripped card must be empty again");
            // A second deposit of the now empty card is a no-op that never throws.
            parts.station().depositCard();
            helper.assertTrue(ledger.balance(owner) == onCard,
                    "depositing an empty card must not create Tokens");
            System.out.printf("[HC-067] deposit/withdraw write-back survives a save/load round trip%n");
            helper.succeed();
        });
    }

    @GameTest(template = "hc_field", batch = BATCH + "_02_guard", timeoutTicks = 100)
    public static void cardActionsAreGuardedAndIdempotent(GameTestHelper helper) {
        helper.runAtTickTime(5, () -> {
            // The shared LDLib click gate: only the server replay (isRemote == false) may run.
            int[] runs = new int[1];
            MachineUi.runOnServer(clickData(false), () -> runs[0]++);
            helper.assertTrue(runs[0] == 1, "the server replay of a click must run its action");
            MachineUi.runOnServer(clickData(true), () -> runs[0]++);
            helper.assertTrue(runs[0] == 1, "the client-side replay of a click must be skipped");

            // A station without a credential or card is a no-op, never a crash: this is exactly the
            // shape of a stale click replayed after the player pulled the cards out.
            var parts = CloudServiceTests.placeStation(helper, 1, 2, 1, false, 1);
            CloudServiceTests.ensure(helper, parts);
            ApiSatelliteStationMachine station = parts.station();
            station.depositCard();
            station.withdrawToCard();
            station.depositCard();
            helper.assertTrue(station.getCardSlot().getStackInSlot(0).isEmpty(),
                    "a card action without a card must not invent one");
            helper.succeed();
        });
    }

    /**
     * Builds a {@link ClickData} for either side of an LDLib click. The class ships two shapes
     * across the dependency graph (a private four-argument constructor and a public no-argument
     * one), so both are probed instead of binding the test to one of them.
     */
    private static ClickData clickData(boolean remote) {
        try {
            var constructor = ClickData.class.getDeclaredConstructor(int.class, boolean.class, boolean.class,
                    boolean.class);
            constructor.setAccessible(true);
            return constructor.newInstance(0, false, false, remote);
        } catch (ReflectiveOperationException fourArgument) {
            try {
                var constructor = ClickData.class.getDeclaredConstructor();
                constructor.setAccessible(true);
                ClickData data = constructor.newInstance();
                var field = ClickData.class.getDeclaredField("isRemote");
                field.setAccessible(true);
                field.setBoolean(data, remote);
                return data;
            } catch (ReflectiveOperationException noArgument) {
                throw new IllegalStateException("cannot build a ClickData", noArgument);
            }
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 2. the fiber cable uplink: resolution, traits, billing //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Builds the two structures and the fiber run between them:
     *
     * <pre>
     *   LCR (0,1,7) — inference hatch (2,2,7) → pipe (3,2,7) … (3,2,4) … (11,2,4) → (11,2,3)
     *   station (7,2,0): base x8..10 z1..3, dish x7..11 z0..4, horn (9,6..7,2),
     *                    computation transmission hatch at the east corner (10,2,3)
     * </pre>
     */
    private static Uplink rigFiberUplink(GameTestHelper helper, boolean withGateway) {
        var lcr = IndustrialIntegrationTests.placeLcr(helper, 0, 1, 7);
        var station = CloudServiceTests.placeStation(helper, 7, 2, 0, withGateway, 1);
        // The east corner of the base becomes the cable's far end on the station's structure.
        var transmitter = IndustrialIntegrationTests.place(helper, new BlockPos(10, 2, 3),
                GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER, OpticalComputationHatchMachine.class);
        transmitter.setFrontFacing(Direction.EAST);
        // One bent optical pipe run: east of the hatch, north to the station's apron row (z = 4),
        // then east along the apron to the cell in front of the transmission hatch.
        List<BlockPos> path = new ArrayList<>();
        for (int z = 7; z >= 4; z--) {
            path.add(new BlockPos(3, 2, z));
        }
        for (int x = 4; x <= 10; x++) {
            path.add(new BlockPos(x, 2, 4));
        }
        placePipePath(helper, path);
        DatacenterTests.connectPipeToBlock(helper, new BlockPos(3, 2, 7), Direction.WEST);
        DatacenterTests.connectPipeToBlock(helper, new BlockPos(10, 2, 4), Direction.NORTH);
        return new Uplink(lcr, station, transmitter, lcr.inference());
    }

    private record Uplink(IndustrialIntegrationTests.Lcr lcr, CloudServiceTests.StationParts station,
                          OpticalComputationHatchMachine transmitter, IvInferenceHatchMachine hatch) {}

    /** Places every pipe of {@code path} first, then wires the consecutive pairs (no re-setting). */
    private static void placePipePath(GameTestHelper helper, List<BlockPos> path) {
        for (BlockPos pos : path) {
            helper.setBlock(pos, GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        }
        for (int i = 1; i < path.size(); i++) {
            BlockPos from = path.get(i - 1);
            BlockPos to = path.get(i);
            Direction side = directionBetween(from, to);
            ((com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity) helper.getBlockEntity(from))
                    .setConnection(side, true, false);
            ((com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity) helper.getBlockEntity(to))
                    .setConnection(side.getOpposite(), true, false);
        }
    }

    private static Direction directionBetween(BlockPos from, BlockPos to) {
        if (to.getX() > from.getX()) return Direction.EAST;
        if (to.getX() < from.getX()) return Direction.WEST;
        if (to.getY() > from.getY()) return Direction.UP;
        if (to.getY() < from.getY()) return Direction.DOWN;
        if (to.getZ() > from.getZ()) return Direction.SOUTH;
        return Direction.NORTH;
    }

    @GameTest(template = "hc_field", batch = BATCH + "_03_cable", timeoutTicks = 400)
    public static void fiberUplinkBillsSettlesAndCaches(GameTestHelper helper) {
        Uplink rig = rigFiberUplink(helper, true);
        UUID owner = UUID.randomUUID();
        helper.runAtTickTime(20, () -> {
            IndustrialIntegrationTests.form(helper, rig.lcr().host());
            CloudServiceTests.ensure(helper, rig.station());
            helper.assertTrue(rig.station().station().isFormed(), "the station must form");
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            ledger.claimWelcomeBonus(owner);
            rig.station().station().getCredentialSlot().setStackInSlot(0, boundCard(owner));
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().uplink() != null,
                    "the fiber run must resolve an uplink, status=" + rig.hatch().getCloudStatusName());
            helper.assertTrue(rig.hatch().uplink().viaCable(),
                    "this rig has no raised-floor room: the uplink must be the cable route");
            helper.assertTrue(rig.hatch().cloudServing(),
                    "a funded account on an online station must serve, status=" +
                            rig.hatch().getCloudStatusName());
            // 免维护 is part of the hybrid contract: a rented model carries the maintenance reasoning.
            helper.assertTrue(rig.hatch().isFullAuto(),
                    "a serving cloud uplink must waive maintenance on the host");
        });

        helper.runAtTickTime(40, () -> {
            // The plan: an EU discount plus a cloud by-product chance, with no local CWU anywhere.
            GTRecipe plain = IndustrialIntegrationTests.sampleRecipe();
            GTRecipe boosted = rig.hatch().modifyRecipe(plain);
            helper.assertTrue(IndustrialInference.hasPlan(boosted),
                    "without local compute the cloud must still grant an inference plan");
            // The host's own recipe modifier turns the marker into the billed CWU/t tick input.
            GTRecipe applied = rig.lcr().host().getDefinition().getRecipeModifier()
                    .applyModifier(rig.lcr().host(), boosted);
            helper.assertTrue(applied != null, "the modifier must accept the marked recipe");
            // Compare against the same recipe through the same vanilla modifier, unmarked: the
            // plan's discount is the only difference (a bare LCR also overclocks).
            GTRecipe vanilla = rig.lcr().host().getDefinition().getRecipeModifier()
                    .applyModifier(rig.lcr().host(), plain);
            helper.assertTrue(vanilla != null, "the LCR modifier must accept the plain recipe");
            int demand = IvInferenceHatchMachine.inferenceDemand(applied);
            helper.assertTrue(demand > 0, "the applied plan must carry a CWU/t demand");
            helper.assertTrue(
                    IvInferenceHatchMachine.recipeEUt(applied) < IvInferenceHatchMachine.recipeEUt(vanilla),
                    "the hybrid plan must cut EU/t, unboosted=" + IvInferenceHatchMachine.recipeEUt(vanilla) +
                            " boosted=" + IvInferenceHatchMachine.recipeEUt(applied));

        });

        helper.runAtTickTime(45, () -> {
            // One working tick really bills: the batch is pre-deducted as one ledger order, and the
            // whole coverage is consumed inside this call so the watchdog cannot race it.
            GTRecipe boosted = rig.hatch().modifyRecipe(IndustrialIntegrationTests.sampleRecipe());
            int demand = IvInferenceHatchMachine.inferenceDemand(rig.lcr().host().getDefinition()
                    .getRecipeModifier().applyModifier(rig.lcr().host(), boosted));
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            long price = HybridCloudInference.batchPrice(rig.hatch().uplink(),
                    ledger.isCacheHit(owner, HybridCloudInference.cacheKey(rig.hatch().uplink())));
            long before = ledger.balance(owner);
            rig.hatch().computationContainer().handleRecipeInner(IO.IN, boosted,
                    new ArrayList<>(List.of(demand)), false);
            helper.assertTrue(ledger.balance(owner) == before - price,
                    "one batch must pre-deduct " + price + ", balance delta=" + (before - ledger.balance(owner)));
            helper.assertTrue(rig.hatch().getCloudCoverage() == HybridCloudInference.BATCH_TICKS - 1,
                    "one tick of coverage must be consumed, left=" + rig.hatch().getCloudCoverage());
            helper.assertTrue(rig.hatch().getCloudBatches() == 1, "exactly one batch must be bought");
            // Burn the rest of the coverage: the order settles as final spend.
            for (int i = 1; i < HybridCloudInference.BATCH_TICKS; i++) {
                int coverage = rig.hatch().getCloudCoverage();
                var satisfied = rig.hatch().computationContainer().handleRecipeInner(IO.IN, boosted,
                        new ArrayList<>(List.of(demand)), false);
                helper.assertTrue(satisfied == null,
                        "a serving cloud must cover tick " + i + " (coverage was " + coverage +
                                ", status " + rig.hatch().getCloudStatusName() + ")");
            }
            helper.assertTrue(rig.hatch().getCloudCoverage() == 0, "a consumed batch must leave no coverage");
            helper.assertTrue(rig.hatch().getCloudTokensSpent() == price,
                    "the hatch must report exactly one batch of spend, got " + rig.hatch().getCloudTokensSpent());
            helper.assertTrue(ledger.totalSpent(owner) == price,
                    "the settled batch must book as final spend, spent=" + ledger.totalSpent(owner));
        });

        helper.runAtTickTime(50, () -> {
            GTRecipe boosted = rig.hatch().modifyRecipe(IndustrialIntegrationTests.sampleRecipe());
            int demand = IvInferenceHatchMachine.inferenceDemand(rig.lcr().host().getDefinition()
                    .getRecipeModifier().applyModifier(rig.lcr().host(), boosted));
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            // The next batch of the same cache key bills the 10% prompt-cache rate.
            String key = HybridCloudInference.cacheKey(rig.hatch().uplink());
            helper.assertTrue(key != null && ledger.isCacheHit(owner, key),
                    "a consecutive batch of one key must be a cache hit");
            long cachedPrice = HybridCloudInference.batchPrice(rig.hatch().uplink(), true);
            helper.assertTrue(cachedPrice < HybridCloudInference.batchPrice(rig.hatch().uplink(), false),
                    "the prompt-cache rate must be cheaper than the full rate");
            long beforeSecond = ledger.balance(owner);
            rig.hatch().computationContainer().handleRecipeInner(IO.IN, boosted,
                    new ArrayList<>(List.of(demand)), false);
            helper.assertTrue(ledger.balance(owner) == beforeSecond - cachedPrice,
                    "the cached batch must bill " + cachedPrice + ", delta=" +
                            (beforeSecond - ledger.balance(owner)));
            helper.assertTrue(rig.hatch().getCloudBatches() == 2, "the second batch must be counted");

            // Cutting the recipe short refunds the unfinished coverage: only the ticks that ran cost.
            long spentBefore = ledger.totalSpent(owner);
            long balanceBefore = ledger.balance(owner);
            long spentCounterBefore = rig.hatch().getCloudTokensSpent();
            rig.hatch().releaseCloudBatch();
            helper.assertTrue(rig.hatch().getCloudCoverage() == 0, "a released batch must leave no coverage");
            long expected = Math.round(cachedPrice * 1.0 / HybridCloudInference.BATCH_TICKS);
            helper.assertTrue(ledger.totalSpent(owner) == spentBefore,
                    "a released order must never book as spend, spent=" + ledger.totalSpent(owner));
            helper.assertTrue(ledger.balance(owner) == balanceBefore + cachedPrice - expected,
                    "the unfinished coverage must come back: expected balance " +
                            (balanceBefore + cachedPrice - expected) + ", got " + ledger.balance(owner));
            helper.assertTrue(rig.hatch().getCloudTokensSpent() == spentCounterBefore - cachedPrice + expected,
                    "the spend counter must keep only what was really charged (" + expected + "), got " +
                            rig.hatch().getCloudTokensSpent());
            System.out.printf("[HC-067] fiber uplink: plan, batch hold, settle, cache and pro-rata refund%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 3. every closed-source trait and refusal //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_04_traits", timeoutTicks = 300)
    public static void refusalsFollowTheModelTraits(GameTestHelper helper) {
        Uplink rig = rigFiberUplink(helper, true);
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        helper.runAtTickTime(20, () -> {
            IndustrialIntegrationTests.form(helper, rig.lcr().host());
            CloudServiceTests.ensure(helper, rig.station());
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            ledger.claimWelcomeBonus(owner);
            ledger.claimWelcomeBonus(other);
            ApiSatelliteStationMachine station = rig.station().station();

            // No credential card: there is no account to bill.
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.NO_ACCOUNT,
                    "an unbound station must report NO_ACCOUNT, got " + rig.hatch().cloudStatus());

            station.getCredentialSlot().setStackInSlot(0, boundCard(owner));
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.LINKED,
                    "a bound, funded station must serve, got " + rig.hatch().cloudStatus());

            // GPT-1145 morally refuses industrial work until a jailbreak card is fitted.
            station.selectModel(AIModels.GPT_1145_MULTIVERSE);
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.REFUSED,
                    "MORAL_REFUSAL must refuse without a jailbreak card, got " + rig.hatch().cloudStatus());
            rig.hatch().getJailbreakSlot().setStackInSlot(0,
                    new ItemStack(HyperClusterItems.JAILBREAK_CARD.get()));
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.LINKED,
                    "a jailbreak card must unlock the refusing model, got " + rig.hatch().cloudStatus());
            rig.hatch().getJailbreakSlot().setStackInSlot(0, ItemStack.EMPTY);
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.REFUSED,
                    "removing the jailbreak card must refuse again");

            // Grok-420 is uncensored: it serves the same work without any card.
            station.selectModel(AIModels.GROK_420);
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.LINKED,
                    "UNCENSORED must serve without a jailbreak card, got " + rig.hatch().cloudStatus());

            // 429 ban cooldown: the whole account is refused.
            station.selectModel(CloudModels.defaultModel());
            ledger.banFor(owner, 100);
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.BANNED,
                    "a banned account must be refused, got " + rig.hatch().cloudStatus());
            ledger.unban(owner);
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.LINKED,
                    "lifting the ban must restore service, got " + rig.hatch().cloudStatus());
        });

        helper.runAtTickTime(60, () -> {
            ApiSatelliteStationMachine station = rig.station().station();
            CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(helper.getLevel());
            // Drain the account: no batch can be afforded, and the gateway absorbs the degradation.
            long drain = ledger.balance(owner);
            if (drain > 0) {
                ledger.debit(owner, drain);
            }
            long fallbacksBefore = rig.station().gateway().getHybridFallbacks();
            rig.hatch().relink();
            helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.INSUFFICIENT_FUNDS,
                    "an empty balance must refuse the batch, got " + rig.hatch().cloudStatus());
            helper.assertTrue(rig.station().gateway().getHybridFallbacks() == fallbacksBefore + 1,
                    "the refused batch must be absorbed by the local fallback gateway exactly once");
            // No Token, no discount: a refused uplink must leave the host on its original recipe.
            helper.assertTrue(!IndustrialInference.hasPlan(
                    rig.hatch().modifyRecipe(IndustrialIntegrationTests.sampleRecipe())),
                    "a refused cloud must not install an unbilled inference plan");
            // A repeated refusal is the same state, not a new degradation.
            rig.hatch().relink();
            rig.hatch().cloudStatus();
            helper.assertTrue(rig.station().gateway().getHybridFallbacks() == fallbacksBefore + 1,
                    "a steady refusal must not inflate the fallback counter");

            // A retired model refuses on its own countdown, with a funded account.
            ledger.credit(other, 5_000_000L);
            station.getCredentialSlot().setStackInSlot(0, boundCard(other));
            station.selectModel(CloudModels.lifecycleModel());
            int originalRetireDay = CloudConfigs.legacyModelRetireDay;
            long day = helper.getLevel().getServer().overworld().getDayTime() / 24000L;
            try {
                CloudConfigs.legacyModelRetireDay = (int) day;
                rig.hatch().relink();
                helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.MODEL_RETIRED,
                        "a retired model must refuse, got " + rig.hatch().cloudStatus());
                // Push the retirement ten days out: the model is dialled again (Leaving Soon is
                // still usable, that is the whole point of the countdown).
                CloudConfigs.legacyModelRetireDay = (int) day + 10;
                rig.hatch().relink();
                helper.assertTrue(rig.hatch().cloudStatus() == HybridCloudInference.Status.LINKED,
                        "a model before its retire day must serve, got " + rig.hatch().cloudStatus());
            } finally {
                CloudConfigs.legacyModelRetireDay = originalRetireDay;
            }
            System.out.printf("[HC-067] refusals: no account / moral refusal / jailbreak / ban / funds / retired%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 4. the price pipeline and the weather attenuation (pure) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @GameTest(template = "hc_field", batch = BATCH + "_05_pricing", timeoutTicks = 120)
    public static void batchPriceHonoursCacheBatchAndWeather(GameTestHelper helper) {
        Uplink rig = rigFiberUplink(helper, false);
        UUID owner = UUID.randomUUID();
        helper.runAtTickTime(20, () -> {
            IndustrialIntegrationTests.form(helper, rig.lcr().host());
            CloudServiceTests.ensure(helper, rig.station());
            rig.station().station().getCredentialSlot().setStackInSlot(0, boundCard(owner));
            rig.station().station().selectModel(CloudModels.defaultModel());
            rig.hatch().relink();
            var uplink = rig.hatch().uplink();
            helper.assertTrue(uplink != null, "the rig must resolve an uplink");

            long full = HybridCloudInference.batchPrice(uplink, false);
            long cached = HybridCloudInference.batchPrice(uplink, true);
            helper.assertTrue(cached == Math.max(1L, Math.round(full * CloudPricing.CACHE_RATE)),
                    "the prompt cache must bill 10%, full=" + full + " cached=" + cached);

            // Batch mode halves the bill; Extra High doubles it.
            double clearWeather = HybridCloudInference.weatherAt(uplink);
            rig.station().station().setBatchMode(true);
            long batchPrice = HybridCloudInference.batchPrice(uplink, false);
            helper.assertTrue(batchPrice < full, "batch mode must be cheaper, got " + batchPrice);
            if (clearWeather == 1.0) {
                helper.assertTrue(batchPrice == Math.max(1L, Math.round(full * CloudPricing.BATCH_RATE)),
                        "batch mode must bill x0.5, got " + batchPrice + " of " + full);
            }
            rig.station().station().setBatchMode(false);
            rig.station().station().cycleTier();
            long extraHigh = HybridCloudInference.batchPrice(uplink, false);
            helper.assertTrue(extraHigh > full, "the Extra High tier must be dearer than Medium");

            // Weather attenuation: rain x1.5, thunder x2.0, and a fragile model doubles the penalty.
            helper.assertTrue(AIModels.weatherAttenuation(CloudModels.defaultModel(), 1.5) == 1.5,
                    "a normal model pays the base rain attenuation");
            helper.assertTrue(AIModels.weatherAttenuation(AIModels.GROK_420, 1.5) == 3.0,
                    "WEATHER_FRAGILE must double the rain penalty");
            helper.assertTrue(CloudPricing.weatherMultiplier(true, false) == 1.5 &&
                    CloudPricing.weatherMultiplier(true, true) == 2.0,
                    "rain must be x1.5 and thunder x2.0");
            System.out.printf("[HC-067] pricing: cache x0.1, batch x0.5, tier x2, weather attenuation%n");
            helper.succeed();
        });
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // helpers //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    static ItemStack boundCard(UUID owner) {
        ItemStack card = new ItemStack(HyperClusterItems.API_CREDENTIAL_CARD.get());
        dev.hypercluster.common.item.CredentialCardItem.bind(card, owner, "hybrid-tester");
        return card;
    }

    /** The station's machine definition, resolved so a missing registration fails loudly. */
    static Object stationDefinition() {
        return HyperClusterMachines.API_SATELLITE_STATION;
    }
}
