package dev.hypercluster.common.machine.datacenter;

import com.gregtechceu.gtceu.api.capability.recipe.CWURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.widget.SlotWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IInteractedMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMaintenanceMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableComputationContainer;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.multiblock.part.OpticalComputationHatchMachine;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.cloud.HybridCloudInference;
import dev.hypercluster.common.machine.cloud.LocalFallbackGatewayMachine;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

/**
 * 0.3 · IV inference coprocessor hatch ({@code hypercluster:iv_inference_hatch}).
 *
 * <p>
 * A GT-style multiblock part (attachable to the data scrubbing tower's structure) that acts as an
 * optical <b>computation receiver</b>: it draws real {@code CWU/t} through an adjacent optical
 * pipe or the raised-floor room's compute providers. It
 * adds one inference chip slot (ordinary or aligned domain edge chips) and a per-recipe contract:
 *
 * <ul>
 * <li>Host recipes whitelisted with the {@code hc_inference_boost} tag (the two base data
 * scrubbing recipes) match under the original rules (2048 EU/t). When this hatch holds a chip and
 * the linked compute providers can deliver, {@link #modifyRecipe} rewrites the recipe into its boosted form:
 * the chip's CWU/t demand (2 for an ordinary domain edge chip, 8 for an aligned one) is added as
 * a tick input and the EU/t drops by the chip's discount (25% / 50%). The demand is then billed
 * every tick through this hatch's native computation container — the discount exists exactly
 * while CWU/t is really consumed. Never a free discount.</li>
 * <li>The tower keeps the original recipe if a chip or enough computation is unavailable.</li>
 * <li>If the CWU/t feed is cut mid-run, a small watchdog marks the host's recipe dirty so the
 * next search falls back to the original rules instead of stalling.</li>
 * </ul>
 */
public class IvInferenceHatchMachine extends OpticalComputationHatchMachine
                                     implements IMachineLife, IMaintenanceMachine, IInteractedMachine {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            IvInferenceHatchMachine.class, OpticalComputationHatchMachine.MANAGED_FIELD_HOLDER);

    /** Recipe data tag: whitelists a recipe for the inference assist (1 = boostable). */
    public static final String INFERENCE_BOOST_TAG = "hc_inference_boost";

    /** Ordinary domain edge chips serve inference demands up to 2 CWU/t. */
    public static final int EDGE_CHIP_MAX_CWU = 2;

    /** Aligned domain edge chips serve inference demands up to 8 CWU/t. */
    public static final int ALIGNED_CHIP_MAX_CWU = 8;

    @Persisted
    protected final CustomItemStackHandler chipSlot;

    /**
     * 0.6.7 · the jailbreak card slot. Only ever needed by a morally refusing closed-source model:
     * with a card fitted the GPT-1145 uplink stops refusing hybrid batches (越狱卡解锁道德拒答).
     */
    @Persisted
    protected final CustomItemStackHandler jailbreakSlot;

    @Persisted
    @DescSynced
    private byte maintenanceProblems = NO_PROBLEMS;
    @Persisted
    private int timeActive;
    @Persisted
    private boolean taped;

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.7 · hybrid cloud inference state //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** The Token order of the cloud batch in flight ({@code ""} = no batch). */
    @Persisted
    protected String cloudOrderId = "";
    /** The account the batch in flight bills. */
    @Persisted
    protected String cloudOwnerUuid = "";
    /** Tokens pre-deducted for the batch in flight. */
    @Persisted
    protected long cloudBatchPrice = 0;
    /** Working ticks of cloud coverage left in the batch in flight. */
    @Persisted
    protected int cloudCoverage = 0;
    /** Lifetime batches this hatch bought (display). */
    @Persisted
    @DescSynced
    protected int cloudBatches = 0;
    /** Lifetime Tokens this hatch spent on the cloud (display). */
    @Persisted
    @DescSynced
    protected long cloudTokensSpent = 0;
    /** Why the hatch is or is not served by the cloud right now (synced, transient). */
    @DescSynced
    protected String cloudStatus = HybridCloudInference.Status.NONE.name();

    @Nullable
    protected TickableSubscription tickSubs;

    private List<MoeRouterRackMachine> attachedRouters = List.of();
    private ShutdownDiagnosis diagnosis = ShutdownDiagnosis.NONE;
    private boolean glmOnline;
    private ItemStack lastCard = ItemStack.EMPTY;
    /** The closed-source uplink this hatch last resolved (re-walked every RELINK_TICKS ticks). */
    @Nullable
    private HybridCloudInference.Uplink uplink;
    private int uplinkAge;
    /** Last by-product chance the cloud contributed, so a change re-arms the recipe search. */
    private int lastCloudChance;

    public IvInferenceHatchMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, false);
        this.chipSlot = new CustomItemStackHandler(1);
        // 0.6.6: every domain's edge chip and every LoRA card (four domains, merged cards included).
        this.chipSlot.setFilter(stack -> isInferenceChip(stack) || stack.getItem() instanceof LoraCardItem);
        this.jailbreakSlot = new CustomItemStackHandler(1);
        this.jailbreakSlot.setFilter(stack -> stack.is(HyperClusterItems.JAILBREAK_CARD.get()));
    }

    @Override
    protected NotifiableComputationContainer createComputationContainer(Object... args) {
        return new NotifiableComputationContainer(this, IO.IN, false) {

            @Override
            public List<Integer> handleRecipeInner(IO io, GTRecipe recipe, List<Integer> left, boolean simulate) {
                if (io != IO.IN || !isInferenceRecipe(recipe)) {
                    return super.handleRecipeInner(io, recipe, left, simulate);
                }
                var host = host();
                if (host == null) {
                    return left;
                }
                int demand = left.stream().mapToInt(Integer::intValue).sum();
                int outstanding = demand - requestInferenceCWUt(host, demand, simulate);
                return outstanding > 0 ? List.of(outstanding) : null;
            }
        };
    }

    private static boolean isInferenceRecipe(GTRecipe recipe) {
        return IndustrialInference.hasPlan(recipe) || recipe.data.contains(INFERENCE_BOOST_TAG);
    }

    private int requestInferenceCWUt(IWorkableMultiController host, int demand, boolean simulate) {
        if (demand <= 0) {
            return 0;
        }
        // Choose one path for the whole charge. A wired endpoint and the floor may share a rack.
        if (computationContainer.requestCWUt(demand, true) >= demand) {
            return simulate ? demand : computationContainer.requestCWUt(demand, false);
        }
        var room = DatacenterOpticalNetwork.floorProviders(host.self());
        if (DatacenterOpticalNetwork.request(room, demand, true, new ArrayList<>()) >= demand) {
            return simulate ? demand : DatacenterOpticalNetwork.request(room, demand, false, new ArrayList<>());
        }
        // 0.6.7 · no local compute or VRAM: rent the shortfall from the closed-source cloud.
        return requestCloudCWUt(demand, simulate);
    }

    private boolean hasInferenceCapacity(IWorkableMultiController host, int demand) {
        return computationContainer.getMaxCWUt() >= demand ||
                DatacenterOpticalNetwork.capacity(DatacenterOpticalNetwork.floorProviders(host.self()),
                        new ArrayList<>()) >= demand ||
                cloudServing();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.7 · hybrid cloud inference (rented closed-source batches) //

    /**
     * Re-walks the room / cable network and reports the uplink that would serve this hatch, or null.
     * Cached for {@value HybridCloudInference#RELINK_TICKS} ticks: a full walk per tick would sweep
     * every optical pipe of the room.
     */
    @Nullable
    public HybridCloudInference.Uplink uplink() {
        return uplink;
    }

    /** True when a jailbreak card is fitted (it unlocks a morally refusing model). */
    public boolean isJailbroken() {
        return !jailbreakSlot.getStackInSlot(0).isEmpty();
    }

    /** The closed-source model currently on the wire, or null when the hatch is purely local. */
    @Nullable
    public AIModelDefinition cloudModel() {
        return cloudServing() ? uplink.model() : null;
    }

    /** True when the resolved uplink passed every refusal test (including the balance check). */
    public boolean cloudServing() {
        return HybridCloudInference.status(uplink, isJailbroken(), holdsCloudBatch()).serving();
    }

    /** The live cloud status of this hatch. */
    public HybridCloudInference.Status cloudStatus() {
        return HybridCloudInference.status(uplink, isJailbroken(), holdsCloudBatch());
    }

    /**
     * True while this hatch owns a live batch. Its own session must not be mistaken for the
     * account's 429 ceiling — a tier-1 account holds exactly one, which is the batch in flight.
     */
    private boolean holdsCloudBatch() {
        return !cloudOrderId.isEmpty();
    }

    /** The status stored for display (persisted names survive a reload). */
    public String getCloudStatusName() {
        return cloudStatus;
    }

    public int getCloudBatches() {
        return cloudBatches;
    }

    public long getCloudTokensSpent() {
        return cloudTokensSpent;
    }

    /** Ticks of the batch in flight still covered ({@code 0} = no batch). */
    public int getCloudCoverage() {
        return cloudCoverage;
    }

    public CustomItemStackHandler getJailbreakSlot() {
        return jailbreakSlot;
    }

    /**
     * The computation container that bills this hatch's CWU/t — and, since 0.6.7, the per-tick
     * consumption of a rented cloud batch. Exposed for the hybrid GameTests, which drive the real
     * billing path instead of a test-only stub.
     */
    public NotifiableComputationContainer computationContainer() {
        return computationContainer;
    }

    /**
     * Charges one tick of inference to the cloud.
     *
     * <p>
     * {@code simulate} is the recipe-search probe: it must never hold an order, it only reports
     * whether a batch <i>could</i> be bought, so the hatch can install the boosted plan. The real
     * ({@code simulate == false}) call buys a batch when none is in flight and burns one tick of
     * its coverage.
     */
    private int requestCloudCWUt(int demand, boolean simulate) {
        HybridCloudInference.Uplink link = uplink;
        var status = HybridCloudInference.status(link, isJailbroken(), holdsCloudBatch());
        reportCloudStatus(status);
        if (!status.serving()) {
            return 0;
        }
        if (simulate) {
            return demand;
        }
        if (cloudCoverage <= 0 && !beginCloudBatch(link)) {
            return 0;
        }
        cloudCoverage--;
        if (cloudCoverage <= 0) {
            settleCloudBatch();
        }
        return demand;
    }

    /**
     * Stores the live status and, on a transition into an economic refusal, hands the work to the
     * station's local fallback gateway (降级兜底): the host keeps running on local silicon with no
     * Token billing, and the gateway counts the degradation for the operator.
     *
     * <p>
     * Only transitions are reported — a hatch blocked for five minutes must not add thousands of
     * fallbacks to the counter.
     */
    private void reportCloudStatus(HybridCloudInference.Status status) {
        String previous = this.cloudStatus;
        this.cloudStatus = status.name();
        if (status.serving() || status.name().equals(previous) || uplink == null) {
            return;
        }
        boolean economic = status == HybridCloudInference.Status.INSUFFICIENT_FUNDS ||
                status == HybridCloudInference.Status.RATE_LIMITED_429 ||
                status == HybridCloudInference.Status.BANNED ||
                status == HybridCloudInference.Status.MODEL_RETIRED ||
                status == HybridCloudInference.Status.REFUSED;
        if (!economic) {
            return;
        }
        for (var part : uplink.station().getParts()) {
            if (part instanceof LocalFallbackGatewayMachine gateway) {
                gateway.recordHybridFallback();
                break;
            }
        }
    }

    /** Pre-deducts one batch: one ledger order for {@value HybridCloudInference#BATCH_TICKS} ticks. */
    private boolean beginCloudBatch(HybridCloudInference.Uplink link) {
        ServerLevel serverLevel = getLevel() instanceof ServerLevel level ? level : null;
        UUID owner = link.owner();
        if (serverLevel == null || owner == null) {
            this.cloudStatus = HybridCloudInference.Status.NO_ACCOUNT.name();
            return false;
        }
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(serverLevel);
        // 429: one session per batch, capped by the account's own tier ceiling (and by its ban).
        if (!ledger.beginSession(owner)) {
            this.cloudStatus = HybridCloudInference.Status.RATE_LIMITED_429.name();
            return false;
        }
        String key = HybridCloudInference.cacheKey(link);
        boolean cacheHit = key != null && ledger.isCacheHit(owner, key);
        long price = HybridCloudInference.batchPrice(link, cacheHit);
        String orderId = UUID.randomUUID().toString();
        CloudTokenLedger.HoldResult hold = ledger.hold(owner, orderId, price);
        if (hold != CloudTokenLedger.HoldResult.GRANTED && hold != CloudTokenLedger.HoldResult.ALREADY_HELD) {
            ledger.endSession(owner);
            this.cloudStatus = HybridCloudInference.Status.INSUFFICIENT_FUNDS.name();
            return false;
        }
        if (key != null) {
            ledger.recordCacheKey(owner, key);
        }
        this.cloudOrderId = orderId;
        this.cloudOwnerUuid = owner.toString();
        this.cloudBatchPrice = price;
        this.cloudCoverage = HybridCloudInference.BATCH_TICKS;
        this.cloudBatches++;
        this.cloudTokensSpent += price;
        this.cloudStatus = HybridCloudInference.Status.LINKED.name();
        return true;
    }

    /** The batch's coverage was consumed: the pre-deduction becomes final spend. */
    private void settleCloudBatch() {
        this.cloudCoverage = 0;
        String orderId = this.cloudOrderId;
        UUID owner = cloudOwner();
        resetCloudBatch();
        if (orderId.isEmpty() || !(getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(serverLevel);
        ledger.settle(orderId);
        if (owner != null) {
            ledger.endSession(owner);
        }
    }

    /**
     * The batch was cut short (recipe finished, hatch detached, machine removed): its unfinished
     * coverage is refunded and only the ticks that really ran are charged — a batch never swallows
     * Tokens, and an interrupted one can never buy a free discount.
     */
    public void releaseCloudBatch() {
        String orderId = this.cloudOrderId;
        int consumed = HybridCloudInference.BATCH_TICKS - this.cloudCoverage;
        long price = this.cloudBatchPrice;
        UUID owner = cloudOwner();
        resetCloudBatch();
        this.cloudCoverage = 0;
        if (orderId.isEmpty() || !(getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(serverLevel);
        ledger.release(orderId); // returns the whole pre-deduction first ...
        if (owner != null) {
            if (price > 0) {
                long spent = consumed <= 0 ? 0L :
                        Math.round(price * (double) consumed / HybridCloudInference.BATCH_TICKS);
                // ... then charges only the covered ticks, capped by what is really left, and the
                // spend counter keeps only what was really charged.
                long charge = Math.min(spent, ledger.balance(owner));
                this.cloudTokensSpent -= price - charge;
                ledger.debit(owner, charge);
            }
            ledger.endSession(owner);
        }
    }

    private void resetCloudBatch() {
        this.cloudOrderId = "";
        this.cloudOwnerUuid = "";
        this.cloudBatchPrice = 0;
        this.cloudCoverage = 0;
    }

    @Nullable
    private UUID cloudOwner() {
        if (cloudOwnerUuid.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(cloudOwnerUuid);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /** Every domain's edge chips (ordinary and red-team aligned) drive the hatch. */
    public static boolean isInferenceChip(ItemStack stack) {
        return TelemetryDomain.isEdgeChip(stack);
    }

    /** CWU/t demand an inserted chip serves: 0 (none / LoRA), 2 (ordinary) or 8 (aligned). */
    public static int chipCapacity(ItemStack chip) {
        if (TelemetryDomain.isAlignedChip(chip)) {
            return ALIGNED_CHIP_MAX_CWU;
        }
        if (TelemetryDomain.isEdgeChip(chip)) {
            return EDGE_CHIP_MAX_CWU;
        }
        return 0;
    }

    /** EU/t discount the inserted chip earns: 25% (ordinary) or 50% (aligned). */
    public static double chipDiscount(ItemStack chip) {
        return chipCapacity(chip) >= ALIGNED_CHIP_MAX_CWU ? 0.5 : 0.25;
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    public boolean shouldOpenUI(Player player, InteractionHand hand,
                                net.minecraft.world.phys.BlockHitResult hit) {
        return true;
    }

    @Override
    public Widget createUIWidget() {
        WidgetGroup group = MachineUi.panel(164, 121);
        // 0.6.7: two 66 px columns — the inference chip / LoRA on the left, the jailbreak card the
        // closed-source MORAL_REFUSAL models demand on the right.
        group.addWidget(MachineUi.label(14, 21, 66, "hypercluster.machine.iv_inference_hatch.label.chip"));
        group.addWidget(MachineUi.label(90, 21, 60, "hypercluster.machine.iv_inference_hatch.label.jailbreak"));
        SlotWidget chip = new SlotWidget(chipSlot, 0, 30, 35, true, true);
        chip.setBackground(GuiTextures.SLOT);
        chip.setHoverTooltips(Component.translatable("hypercluster.machine.iv_inference_hatch.chip_slot"));
        group.addWidget(chip);
        SlotWidget jailbreak = new SlotWidget(jailbreakSlot, 0, 108, 35, true, true);
        jailbreak.setBackground(GuiTextures.SLOT);
        jailbreak.setHoverTooltips(Component.translatable("hypercluster.machine.iv_inference_hatch.jailbreak_slot"));
        group.addWidget(jailbreak);
        group.addWidget(MachineUi.display(8, 62, 148, 51, GuiTextures.DISPLAY,
                MachineUi.statusText(isRemote(), lines -> {
                    lines.add(diagnosticText());
                    lines.add(cloudLine());
                })));
        return group;
    }

    /**
     * 0.6.7 · the hybrid-cloud line: which station serves this hatch, how many batches it bought
     * and — when it does not — the exact refusal (no link / no account / 429 / retired / refused /
     * insufficient funds / occluded horn).
     */
    private Component cloudLine() {
        HybridCloudInference.Uplink link = uplink;
        HybridCloudInference.Status status = cloudStatus();
        if (link == null) {
            return Component.translatable(status.key()).withStyle(net.minecraft.ChatFormatting.GRAY);
        }
        Component model = Component.translatable(link.model().displayKey())
                .withStyle(net.minecraft.ChatFormatting.AQUA);
        Component route = Component.translatable(link.viaCable() ?
                "hypercluster.machine.iv_inference_hatch.cloud.route.cable" :
                "hypercluster.machine.iv_inference_hatch.cloud.route.floor");
        if (!status.serving()) {
            return Component.translatable(status.key(), model, route)
                    .withStyle(net.minecraft.ChatFormatting.RED);
        }
        return Component.translatable("hypercluster.machine.iv_inference_hatch.cloud.serving", model, route,
                Component.literal(String.valueOf(cloudBatches)).withStyle(net.minecraft.ChatFormatting.GREEN),
                Component.literal(String.valueOf(cloudCoverage)).withStyle(net.minecraft.ChatFormatting.GREEN))
                .withStyle(net.minecraft.ChatFormatting.GRAY);
    }

    public ShutdownDiagnosis diagnosis() {
        return diagnosis;
    }

    public boolean hasGlmDiagnosis() {
        return glmOnline;
    }

    private Component diagnosticText() {
        return glmOnline ? diagnosis.message() : Component.translatable("hypercluster.diagnosis.offline");
    }

    @Override
    public void addMultiText(List<Component> textList) {
        if (glmOnline) {
            textList.add(diagnosticText());
        }
        // 0.6.7 · the controller's own display reports the rented uplink as well.
        if (uplink != null) {
            textList.add(cloudLine());
        }
    }

    @Override
    public boolean isFullAuto() {
        return automaticMaintenance();
    }

    @Override
    public byte startProblems() {
        return NO_PROBLEMS;
    }

    @Override
    public byte getMaintenanceProblems() {
        return maintenanceProblems;
    }

    @Override
    public void setMaintenanceProblems(byte problems) {
        maintenanceProblems = problems;
    }

    @Override
    public int getTimeActive() {
        return timeActive;
    }

    @Override
    public void setTimeActive(int time) {
        timeActive = time;
    }

    @Override
    public boolean isTaped() {
        return taped;
    }

    @Override
    public void setTaped(boolean taped) {
        this.taped = taped;
    }

    // GT's normal tape repair, without taking the one hardware slot away from the player.
    @Override
    public InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                   BlockHitResult hit) {
        var held = player.getItemInHand(hand);
        if (hasMaintenanceProblems() && held.is(GTItems.DUCT_TAPE.get())) {
            if (!isRemote()) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                setMaintenanceProblems(NO_PROBLEMS);
                setTaped(true);
                var host = host();
                if (host != null) {
                    requestRecipeSearch(host.getRecipeLogic());
                }
            }
            return InteractionResult.sidedSuccess(isRemote());
        }
        return IInteractedMachine.super.onUse(state, level, pos, player, hand, hit);
    }

    public CustomItemStackHandler getChipSlot() {
        return chipSlot;
    }

    @Override
    public void onMachineRemoved() {
        releaseCloudBatch();
        clearInventory(chipSlot);
        clearInventory(jailbreakSlot);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Lifecycle //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void addedToController(IMultiController controller) {
        super.addedToController(controller);
        this.tickSubs = subscribeServerTick(this.tickSubs, this::watchdogTick);
    }

    @Override
    public void removedFromController(IMultiController controller) {
        super.removedFromController(controller);
        releaseCloudBatch();
        clearDiagnostics();
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    @Override
    public void onUnload() {
        releaseCloudBatch();
        clearDiagnostics();
        super.onUnload();
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Inference contract //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public GTRecipe modifyRecipe(GTRecipe recipe) {
        if (recipe == null || !isFormed()) {
            return recipe;
        }
        var host = host();
        repairIfAutomatic(host);
        if (!(host != null && host.self() instanceof dev.hypercluster.common.machine.DataScrubbingTowerMachine)) {
            recipe = IMaintenanceMachine.super.modifyRecipe(recipe);
        }
        if (recipe == null) {
            return null;
        }
        if (!recipe.data.contains(INFERENCE_BOOST_TAG)) {
            if (host == null || !eligibleForIndustrialInference(host, recipe)) {
                return recipe;
            }
            var plan = IndustrialInference.plan((WorkableElectricMultiblockMachine) host.self(), recipe,
                    chipSlot.getStackInSlot(0), onlineRouters(host), cloudModel());
            return plan != null && requestInferenceCWUt(host, plan.demand(), true) >= plan.demand() ?
                    IndustrialInference.mark(recipe, plan) : recipe;
        }
        ItemStack chip = chipSlot.getStackInSlot(0);
        int demand = chipCapacity(chip);
        if (host == null || demand <= 0) {
            return recipe; // no chip: original rules.
        }
        // Simulate only: the real per-tick billing runs through this hatch's computation
        // container while the recipe works (never a free discount).
        int granted = requestInferenceCWUt(host, demand, true);
        if (granted < demand) {
            return recipe; // no CWU/t right now: original rules.
        }
        long boostedEUt = Math.max(1,
                Math.round(recipeEUt(recipe) * (1.0 - chipDiscount(chip))));
        return boostRecipe(recipe, demand, boostedEUt);
    }

    private static boolean eligibleForIndustrialInference(IWorkableMultiController host, GTRecipe recipe) {
        return host.self() instanceof WorkableElectricMultiblockMachine electric &&
                electric.getDefinition().getId().getNamespace().equals("gtceu") &&
                !recipe.getTickInputContents(EURecipeCapability.CAP).isEmpty() && inferenceDemand(recipe) == 0;
    }

    /** The recipe's EU/t from its EU tick input (0 if it has none). */
    public static long recipeEUt(GTRecipe recipe) {
        List<Content> eu = recipe.tickInputs.get(EURecipeCapability.CAP);
        if (eu == null || eu.isEmpty()) {
            return 0;
        }
        return EURecipeCapability.CAP.of(eu.get(0).content).voltage();
    }

    /**
     * The boosted rewrite: add the CWU/t demand as a tick input (billed every tick through this
     * hatch's computation container) and run the recipe at the discounted EU/t.
     */
    public static GTRecipe boostRecipe(GTRecipe recipe, int demand, long boostedEUt) {
        GTRecipe copy = recipe.copy();
        List<Content> cwu = new ArrayList<>();
        cwu.add(new Content(demand, com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic
                .getMaxChancedValue(),
                com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic.getMaxChancedValue(), 0));
        copy.tickInputs.put(CWURecipeCapability.CAP, cwu);
        List<Content> eu = copy.tickInputs.get(EURecipeCapability.CAP);
        if (eu != null && !eu.isEmpty()) {
            Content content = eu.get(0);
            EnergyStack stack = EURecipeCapability.CAP.of(content.content);
            List<Content> replacement = new ArrayList<>();
            replacement.add(new Content(new EnergyStack(boostedEUt, stack.amperage()),
                    content.chance, content.maxChance, content.tierChanceBoost));
            copy.tickInputs.put(EURecipeCapability.CAP, replacement);
        }
        return copy;
    }

    /** CWU/t demanded by the currently running (boosted) recipe, 0 for ordinary recipes. */
    public static int inferenceDemand(GTRecipe recipe) {
        List<Content> cwu = recipe.tickInputs.get(CWURecipeCapability.CAP);
        if (cwu == null || cwu.isEmpty()) {
            return 0;
        }
        int demand = 0;
        for (Content content : cwu) {
            demand += CWURecipeCapability.CAP.of(content.content);
        }
        return demand;
    }

    @Override
    public boolean onWorking(IWorkableMultiController host) {
        repairIfAutomatic(host);
        if (host.self() instanceof dev.hypercluster.common.machine.DataScrubbingTowerMachine) {
            return true;
        }
        return IMaintenanceMachine.super.onWorking(host);
    }

    protected void watchdogTick() {
        var host = host();
        if (host == null || getLevel() == null || isRemote()) {
            return;
        }
        var logic = host.getRecipeLogic();
        var routers = onlineRouters(host);
        var card = chipSlot.getStackInSlot(0);
        boolean glm = routers.stream().anyMatch(IvInferenceHatchMachine::isGlm);
        boolean relinked = refreshUplink(host);
        int cloudChance = IndustrialInference.cloudChance(cloudModel());
        if (!ItemStack.isSameItemSameTags(card, lastCard) || !routers.equals(attachedRouters) || glm != glmOnline ||
                relinked || cloudChance != lastCloudChance) {
            requestRecipeSearch(logic);
            lastCard = card.copy();
            lastCloudChance = cloudChance;
        }
        releaseStaleCloudBatch(logic);
        repairIfAutomatic(host, glm);

        updateRunningInference(host, card, routers);

        glmOnline = glm;
        diagnosis = glm ? ShutdownDiagnosis.inspect(host) : ShutdownDiagnosis.NONE;
        for (var router : attachedRouters) {
            if (!routers.contains(router)) {
                router.updateDiagnostic(this, ShutdownDiagnosis.NONE);
            }
        }
        for (var router : routers) {
            router.updateDiagnostic(this, diagnosis);
        }
        attachedRouters = routers;
    }

    private void updateRunningInference(IWorkableMultiController host, ItemStack card,
                                        List<MoeRouterRackMachine> routers) {
        var logic = host.getRecipeLogic();
        GTRecipe last = logic.getLastRecipe();
        if (last == null || logic.isSuspend() || logic.getDuration() <= 0) {
            return;
        }
        boolean tower = last.data.contains(INFERENCE_BOOST_TAG);
        boolean industrial = IndustrialInference.hasPlan(last);
        if (!tower && !industrial && !eligibleForIndustrialInference(host, last)) {
            return;
        }

        var plan = !tower && host.self() instanceof WorkableElectricMultiblockMachine electric ?
                IndustrialInference.plan(electric, last, card, routers, cloudModel()) : null;
        int demand = inferenceDemand(last);
        if (demand == 0) {
            int nextDemand = tower ? chipCapacity(card) : plan == null ? 0 : plan.demand();
            if (nextDemand > 0 && requestInferenceCWUt(host, nextDemand, true) >= nextDemand) {
                // Some GT hosts reuse the last recipe after completion. Re-evaluate at the batch boundary.
                logic.markLastRecipeDirty();
            }
        } else if (industrial && !IndustrialInference.matchesPlan(last, plan) ||
                !hasInferenceCapacity(host, demand) ||
                logic.isWaiting() && requestInferenceCWUt(host, demand, true) < demand) {
                    // The inputs were already consumed. Interrupt and search again using the available paths.
                    logic.markLastRecipeDirty();
                    logic.interruptRecipe();
                }
    }

    /**
     * 0.6.7 · re-walks the room / cable uplink every {@value HybridCloudInference#RELINK_TICKS}
     * ticks. Returns true when the resolved uplink changed, which re-arms the recipe search so a
     * newly wired station (or a newly fitted jailbreak card) takes effect immediately.
     */
    private boolean refreshUplink(IWorkableMultiController host) {
        uplinkAge++;
        if (uplink != null && uplinkAge < HybridCloudInference.RELINK_TICKS) {
            return false;
        }
        uplinkAge = 0;
        if (!(getLevel() instanceof ServerLevel)) {
            return false;
        }
        var previous = uplink;
        this.uplink = HybridCloudInference.resolve(host.self());
        reportCloudStatus(HybridCloudInference.status(uplink, isJailbroken(), holdsCloudBatch()));
        if (previous == null && uplink == null) {
            return false;
        }
        if (previous == null || uplink == null) {
            return true;
        }
        return previous.station() != uplink.station() || previous.model() != uplink.model();
    }

    /**
     * 0.6.7 · forces the network walk now (a freshly built cable, a freshly bound credential card,
     * a test). Returns true when the resolved uplink changed.
     */
    public boolean relink() {
        IWorkableMultiController host = host();
        if (host == null) {
            return false;
        }
        this.uplinkAge = HybridCloudInference.RELINK_TICKS;
        return refreshUplink(host);
    }

    /** A batch is only ever paid while a boosted recipe really runs: refund the rest. */
    private void releaseStaleCloudBatch(RecipeLogic logic) {
        if (cloudOrderId.isEmpty()) {
            return;
        }
        GTRecipe last = logic.getLastRecipe();
        boolean running = last != null && inferenceDemand(last) > 0 &&
                logic.getStatus() == RecipeLogic.Status.WORKING;
        if (!running) {
            releaseCloudBatch();
        }
    }

    private void clearDiagnostics() {
        for (var router : attachedRouters) {
            router.updateDiagnostic(this, ShutdownDiagnosis.NONE);
        }
        attachedRouters = List.of();
        glmOnline = false;
        diagnosis = ShutdownDiagnosis.NONE;
    }

    private boolean automaticMaintenance() {
        var host = host();
        return chipCapacity(chipSlot.getStackInSlot(0)) == ALIGNED_CHIP_MAX_CWU ||
                host != null && onlineRouters(host).stream().anyMatch(IvInferenceHatchMachine::isGlm) ||
                // 0.6.7 · a rented closed-source model carries the maintenance reasoning itself,
                // which is the 免维护 half of the hybrid contract.
                cloudServing();
    }

    private void repairIfAutomatic(@Nullable IWorkableMultiController host) {
        repairIfAutomatic(host, host != null && onlineRouters(host).stream().anyMatch(IvInferenceHatchMachine::isGlm));
    }

    private void repairIfAutomatic(@Nullable IWorkableMultiController host, boolean glm) {
        if (host == null || !glm && chipCapacity(chipSlot.getStackInSlot(0)) != ALIGNED_CHIP_MAX_CWU) {
            return;
        }
        for (var part : host.getParts()) {
            if (part instanceof IMaintenanceMachine maintenance && maintenance.hasMaintenanceProblems()) {
                maintenance.setMaintenanceProblems(NO_PROBLEMS);
                requestRecipeSearch(host.getRecipeLogic());
            }
        }
    }

    private static void requestRecipeSearch(RecipeLogic logic) {
        logic.markLastRecipeDirty();
        logic.updateTickSubscription();
    }

    private static boolean isGlm(MoeRouterRackMachine router) {
        var model = router.loadedModel();
        return model == AIModels.GLM_2333_FLASH || model == AIModels.GLM_2333_MAX;
    }

    private List<MoeRouterRackMachine> onlineRouters(IWorkableMultiController host) {
        return DatacenterOpticalNetwork.modelRouters(host.self()).stream()
                .filter(MoeRouterRackMachine::isInferenceOnline).toList();
    }

    @Nullable
    private IWorkableMultiController host() {
        for (var controller : getControllers()) {
            if (controller instanceof IWorkableMultiController workable) {
                return workable;
            }
        }
        return null;
    }
}
