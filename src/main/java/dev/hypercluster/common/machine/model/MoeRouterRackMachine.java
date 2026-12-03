package dev.hypercluster.common.machine.model;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.widget.ToggleButtonWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMaintenanceMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockDisplayText;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.client.model.machine.MachineRenderState;

import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.CombinedInvWrapper;
import net.minecraftforge.items.wrapper.RangedWrapper;

import dev.hypercluster.common.data.HyperClusterFluids;
import dev.hypercluster.common.data.HyperClusterSounds;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.datacenter.DatacenterFloorNetwork;
import dev.hypercluster.common.machine.datacenter.DatacenterHardwareHatchMachine;
import dev.hypercluster.common.machine.datacenter.DatacenterOpticalNetwork;
import dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine;
import dev.hypercluster.common.machine.datacenter.KvCacheRating;
import dev.hypercluster.common.machine.datacenter.ShutdownDiagnosis;
import dev.hypercluster.common.machine.datacenter.VramConsumer;
import dev.hypercluster.common.machine.datacenter.VramLedger;
import dev.hypercluster.common.machine.datacenter.VramStorageRackMachine;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;
import dev.hypercluster.common.sound.MachineAlerts;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * 0.6.1 · MoE routing control cabinet ({@code hypercluster:moe_router_rack}).
 *
 * <p>
 * The open-camp deployment hub: a 5×5×5 stepped cluster that hosts open-weight models inside the
 * cluster's VRAM pool. One deployment slot takes an {@code open_weight_module}; the cabinet then
 * asks the pool for that model's VRAM (plus any LoRA cards and DeepThink reserve) and either:
 *
 * <ul>
 * <li><b>loads it</b> — {@link State#ONLINE}, resident in memory, consuming CWU/t every tick;</li>
 * <li><b>refuses with OOM</b> — not enough TB online, the load is rejected and nothing is
 * consumed.</li>
 * </ul>
 *
 * <p>
 * <b>Pulling the card or losing the memory cabinet drops the model immediately</b> (下线): the
 * tick loop re-checks the pool every tick, so a pulled module or a dark memory rack takes the model
 * offline on the very next tick.
 *
 * <p>
 * <b>Qwen LoRA extension.</b> Models carrying {@link AIModelDefinition.Trait#LORA_SLOTS} expose
 * {@value #LORA_SLOTS} LoRA slots; the 0.2.1 mining/chemical LoRA cards ride there, each
 * costing extra VRAM and CWU/t and stacking its own by-product specialisation.
 *
 * <p>
 * <b>DeepThink.</b> Models carrying {@link AIModelDefinition.Trait#DEEP_THINK} get a charge
 * switch; while charged they reserve extra VRAM and force probability by-products to 100%.
 *
 * <p>
 * <b>0.6.6 · the reservation is real.</b> The TB a deployment needs is <b>reserved</b> in the
 * connected memory cabinets for as long as the model is resident (LOADING included), see
 * {@link VramLedger}; another router or a pretraining cluster on the same pool only sees what is
 * left and gets OOM instead of silently sharing the same terabytes. 停机 (soft mallet), losing
 * power, pulling the weights and tearing the structure down all release the reservation at once —
 * and a model that left memory pays the cold start again when it comes back.
 */
public class MoeRouterRackMachine extends WorkableElectricMultiblockMachine
                                  implements IMachineLife, DatacenterHardwareHatchMachine.HardwareHost,
                                  IOpticalComputationProvider, VramConsumer {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            MoeRouterRackMachine.class, WorkableElectricMultiblockMachine.MANAGED_FIELD_HOLDER);

    /** LoRA extension slots the router exposes for LoRA-capable models. */
    public static final int LORA_SLOTS = 4;

    /** Chebyshev reach (blocks) for the memory pool and compute providers. */
    public static final int POOL_RANGE = 16;

    /** 0.6.5 · floor of the LOADING cold-start bar (ticks), even for the smallest model. */
    public static final int MIN_LOAD_TICKS = 20;

    /** Deployment state of the router. */
    public enum State {
        /** No weights in the deployment slot. */
        EMPTY,
        /** Weights present but the model is not resident yet. */
        LOADING,
        /** Model resident in cluster memory. */
        ONLINE,
        /** Not enough cluster VRAM to load the model. */
        OOM,
        /** The memory pool or compute feed went away while loaded. */
        EVICTED,
        /** Paused with a soft mallet. */
        PAUSED,
        /** Maintenance problems unfixed. */
        MAINTENANCE
    }

    @Persisted
    protected final CustomItemStackHandler modelSlot;
    @Persisted
    protected final CustomItemStackHandler loraSlot;
    private final IItemHandlerModifiable legacyHardware;

    @javax.annotation.Nullable
    protected IMaintenanceMachine maintenance;
    @javax.annotation.Nullable
    protected TickableSubscription tickSubs;

    /** Loaded model identity, persisted so a reload re-validates against the pool. */
    @Persisted
    @DescSynced
    protected String loadedModelId = "";
    @Persisted
    @DescSynced
    protected State state = State.EMPTY;
    @Persisted
    @DescSynced
    protected boolean deepThink = false;
    @Persisted
    @DescSynced
    protected int lastVramTb = 0;
    @Persisted
    @DescSynced
    protected int loadProgressTicks = 0;
    @Persisted
    @DescSynced
    protected int lastCwu = 0;

    /**
     * 0.6.3 · manual "show the display" switch for the floating 6×6 screen. Persisted and
     * synced so the client renderer can read it directly.
     */
    @Persisted
    @DescSynced
    protected boolean showScreen = false;
    @DescSynced
    protected boolean screenLit;

    /**
     * 0.6.6 · mirror of the memory cabinets this router reserved from, so the reservation can be
     * released even after the structure broke. Written only by {@link VramLedger}.
     */
    @Persisted
    protected final List<BlockPos> reservedVramRacks = new ArrayList<>();

    /** 0.6.3: stamp of the last terminal_alert cue, throttled by {@link MachineAlerts}. */
    protected long lastAlertTick = MachineAlerts.NEVER;

    private final Map<IvInferenceHatchMachine, ShutdownDiagnosis> alerts = new HashMap<>();
    private ShutdownDiagnosis lastDiagnosis = ShutdownDiagnosis.NONE;

    public MoeRouterRackMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
        this.modelSlot = DatacenterHardwareHatchMachine.componentSlots(1);
        this.modelSlot.setFilter(stack -> stack.is(HyperClusterItems.OPEN_WEIGHT_MODULE.get()));
        this.loraSlot = DatacenterHardwareHatchMachine.componentSlots(LORA_SLOTS);
        // 0.6.6: every LoRA card fits the slot — the four domain cards and merged cards. Whether
        // it takes effect is decided per deployment by its family (see effectiveLoraCards).
        this.loraSlot.setFilter(stack -> stack.getItem() instanceof LoraCardItem);
        this.legacyHardware = new CombinedInvWrapper(modelSlot, loraSlot);
        // 0.6.3: every hardware movement through the deployment or LoRA slots clicks.
        this.modelSlot.setOnContentsChanged(this::onHardwareChanged);
        this.loraSlot.setOnContentsChanged(this::onHardwareChanged);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Accessors //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public State getState() {
        return state;
    }

    @Nullable
    public AIModelDefinition loadedModel() {
        return loadedModelId.isEmpty() ? null : AIModels.catalog().get(loadedModelId);
    }

    public String getLoadedModelId() {
        return loadedModelId;
    }

    public boolean isDeepThink() {
        return deepThink;
    }

    /**
     * 0.6.7 · server-only. The DeepThink switch is persisted and synced, and LDLib replays the
     * toggle callback on both sides: a client-side write would be reverted by the next sync packet.
     */
    public void setDeepThink(boolean value) {
        if (isRemote()) {
            return;
        }
        this.deepThink = value;
    }

    public int getLastVramTb() {
        return lastVramTb;
    }

    /** 0.6.5 — ticks already burned on the current LOADING cold start (0 when resident). */
    public int getLoadProgressTicks() {
        return loadProgressTicks;
    }

    public int getLastCwu() {
        return lastCwu;
    }

    public IItemHandlerModifiable getModelSlot() {
        return new RangedWrapper(hardwareInventory(), 0, 1);
    }

    public IItemHandlerModifiable getLoraSlot() {
        return new RangedWrapper(hardwareInventory(), 1, LORA_SLOTS + 1);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.3 · floating 6×6 display //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** Blocks between the cabinet roof and the bottom edge of the floating screen. */
    public static final float SCREEN_LIFT_BLOCKS = 0.75F;

    public boolean isShowScreen() {
        return showScreen;
    }

    /** 0.6.7 · server-only for the same reason as {@link #setDeepThink(boolean)}. */
    public void setShowScreen(boolean value) {
        if (isRemote()) {
            return;
        }
        this.showScreen = value;
        updateScreenState();
    }

    /**
     * Is any DeepSeek-V6767 model deployed? A module sitting in the deployment slot counts: the
     * display contract is about a deployed model, not about the load having finished.
     */
    public boolean hasDeepSeekDeployed() {
        AIModelDefinition model = modelInSlot();
        return model != null && model.id().getPath().startsWith("deepseek_v6767");
    }

    public boolean isScreenLit() {
        return screenLit;
    }

    private void updateScreenState() {
        // GTCEu assembles the controller's energy capabilities on the server.
        if (getLevel() instanceof ServerLevel) {
            screenLit = isFormed() && !isInValid() && (showScreen || hasDeepSeekDeployed()) && hasPower();
        }
    }

    /** True while an energy hatch can actually feed the cabinet. */
    public boolean hasPower() {
        IEnergyContainer energy = getEnergyContainer();
        return energy != null && energy.getEnergyCapacity() > 0 && energy.getEnergyStored() > 0;
    }

    public boolean isInferenceOnline() {
        var model = loadedModel();
        // 0.6.6: "enough memory" now means "this router holds its reservation", not "the pool is
        // big enough on paper" — a pool shared with another resident model is not free memory.
        return isFormed() && state == State.ONLINE && hasPower() && model != null && model == modelInSlot() &&
                reservedTerabytes() >= deploymentTerabytes();
    }

    public void updateDiagnostic(IvInferenceHatchMachine hatch, ShutdownDiagnosis reason) {
        if (reason == ShutdownDiagnosis.NONE) {
            alerts.remove(hatch);
        } else if (alerts.put(hatch, reason) != reason) {
            lastDiagnosis = reason;
        }
    }

    @Override
    public int requestCWUt(int demand, boolean simulate, Collection<IOpticalComputationProvider> seen) {
        if (seen.contains(this) || !isInferenceOnline()) {
            return 0;
        }
        seen.add(this);
        return DatacenterOpticalNetwork.request(DatacenterOpticalNetwork.providers(this, true), demand, simulate, seen);
    }

    @Override
    public int getMaxCWUt(Collection<IOpticalComputationProvider> seen) {
        if (seen.contains(this) || !isInferenceOnline()) {
            return 0;
        }
        seen.add(this);
        return DatacenterOpticalNetwork.capacity(DatacenterOpticalNetwork.providers(this, true), seen);
    }

    @Override
    public boolean canBridge(Collection<IOpticalComputationProvider> seen) {
        return true;
    }

    /** Vertical offset (blocks) from the controller centre to the screen's bottom edge. */
    public float screenCenterUp() {
        return SCREEN_LIFT_BLOCKS;
    }

    /** Horizontal offset (blocks) from the controller centre to the screen's centre. */
    public float screenCenterLeft() {
        return 0.0F;
    }

    /** Every LoRA card currently inserted, in slot order (effective for the model or not). */
    public List<ItemStack> installedLoraCards() {
        var slots = hardwareInventory();
        List<ItemStack> cards = new ArrayList<>();
        for (int i = 1; i <= LORA_SLOTS; i++) {
            ItemStack stack = DatacenterHardwareHatchMachine.installedStack(slots, i);
            if (stack.getItem() instanceof LoraCardItem) {
                cards.add(stack);
            }
        }
        return cards;
    }

    /**
     * 0.6.6 · the LoRA cards that take effect on the deployed model: the installed cards whose
     * engraved family matches the model's (插到其他家族无效). An untagged pre-0.6.6 card counts
     * as Qwen — the model it was made for — so old cards keep working where they always did.
     */
    public List<ItemStack> effectiveLoraCards() {
        List<ItemStack> effective = new ArrayList<>();
        AIModelDefinition model = modelInSlot();
        if (model != null) {
            for (ItemStack card : installedLoraCards()) {
                if (LoraCardItem.matchesFamily(card, model.family())) {
                    effective.add(card);
                }
            }
        }
        return effective;
    }

    /** 0.6.6 · installed cards that sit idle: their family differs from the deployed model's. */
    public int getInertLoraCount() {
        return installedLoraCards().size() - effectiveLoraCards().size();
    }

    /** LoRA cards that take effect on the deployed model (family-bound since 0.6.6). */
    public int getLoraCount() {
        return effectiveLoraCards().size();
    }

    /** 0.6.6 · EU/t the effective backdoored cards leak while the model is resident. */
    public long backdoorEUt() {
        long draw = 0L;
        for (ItemStack card : effectiveLoraCards()) {
            draw += LoraCardItem.backdoorEUt(card);
        }
        return draw;
    }

    /**
     * 0.6.6 · the red-team certification (A/B/C, 0 = none) of the weights in the deployment slot.
     * It decides the unit price the model earns from compute outsourcing and outward API serving.
     */
    public int deployedCertification() {
        return OpenWeightModuleItem.cert(
                DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0));
    }

    /**
     * 0.6.8 · the deployed weights themselves: the inference plans read the persisted quality
     * flags (GRPO reinforcement, balanced mix, overfit, watermark) straight off this stack.
     */
    public ItemStack deployedModuleStack() {
        return DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0).copy();
    }

    /** 0.6.8 · the highest GRPO reinforcement level currently deployed on this router. */
    public int deployedGrpoLevel() {
        return OpenWeightModuleItem.grpo(
                DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0));
    }

    /** 0.6.8 · true when the deployed weights carry the provider watermark (quality down). */
    public boolean deployedWatermarked() {
        return OpenWeightModuleItem.isWatermarked(
                DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0));
    }

    /** 0.6.8 · the overfit level of the deployed weights ({@code 0} for a clean deployment). */
    public int deployedOverfitLevel() {
        return OpenWeightModuleItem.overfit(
                DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0));
    }

    /** 0.6.8 · true when the deployed weights carry the balanced domain-mix bonus. */
    public boolean deployedBalanced() {
        return OpenWeightModuleItem.isBalanced(
                DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Cluster pool //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Cluster VRAM pool (TB). An optical switch in range publishes the whole room's memory;
     * without a switch the router sums the memory cabinets directly.
     */
    public int poolTerabytes() {
        return DatacenterOpticalNetwork.memoryRacks(this).stream()
                .mapToInt(VramStorageRackMachine::getTerabytesOnline).sum();
    }

    public int poolCwu() {
        return DatacenterOpticalNetwork.available(this);
    }

    public AIModelDefinition modelInSlot() {
        ItemStack stack = DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0);
        if (stack.isEmpty()) {
            return null;
        }
        // 0.6.5 strict identity: the deployment slot's own weights decide the model — the tag on
        // the module is the contract. Pre-0.6.5 weights (no tag) are Qwen 9187 Pro-Max-Ultra.
        var model = AIModels.catalog().get(dev.hypercluster.common.item.OpenWeightModuleItem.modelId(stack));
        if (model != null && model.isLocal() &&
                model.servesDomain(dev.hypercluster.common.item.OpenWeightModuleItem.domain(stack))) {
            return model;
        }
        return null;
    }

    /** The quantisation level of the deployed weights ({@code fp16}/{@code int8}/{@code int4}). */
    public String deployedQuant() {
        ItemStack stack = DatacenterHardwareHatchMachine.installedStack(hardwareInventory(), 0);
        return stack.isEmpty() ? dev.hypercluster.common.item.OpenWeightModuleItem.QUANT_FP16 :
                dev.hypercluster.common.item.OpenWeightModuleItem.quant(stack);
    }

    /** VRAM the current deployment would need, including LoRAs and DeepThink. */
    public int requiredTerabytes() {
        AIModelDefinition model = modelInSlot();
        if (model == null) {
            return 0;
        }
        return model.vramFor(effectiveLoraCards(), deepThink && model.has(AIModelDefinition.Trait.DEEP_THINK));
    }

    /**
     * 0.6.6 · VRAM the deployment must <b>reserve</b>: the quantisation-aware footprint of the
     * weights in the slot plus their LoRAs (each by rank and merge) and DeepThink. This is the
     * number the ledger books.
     */
    public int deploymentTerabytes() {
        AIModelDefinition model = modelInSlot();
        if (model == null) {
            return 0;
        }
        return model.vramForQuantized(effectiveLoraCards(),
                deepThink && model.has(AIModelDefinition.Trait.DEEP_THINK), deployedQuant());
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 · VRAM reservation (防双花) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** TB this router currently has reserved across its connected memory cabinets. */
    public int reservedTerabytes() {
        return VramLedger.heldBy(this);
    }

    @Override
    public int vramDemandTb() {
        return reservedVramRacks.isEmpty() ? 0 : deploymentTerabytes();
    }

    @Override
    public int vramReservedTb() {
        return reservedTerabytes();
    }

    @Override
    public List<BlockPos> reservedVramRacks() {
        return reservedVramRacks;
    }

    /** Gives every reserved terabyte back to the cabinets (停机 / 拆毁 / 逐出). */
    protected void releaseVram() {
        VramLedger.release(this);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Tick //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        DatacenterFloorNetwork.formed(this);
        this.maintenance = null;
        for (var part : getParts()) {
            if (part instanceof IMaintenanceMachine maintenanceMachine) {
                this.maintenance = maintenanceMachine;
            }
        }
        updateTickSubscription();
        tick();
    }

    @Override
    public void onStructureInvalid() {
        alerts.clear();
        DatacenterFloorNetwork.detached(this);
        super.onStructureInvalid();
        this.maintenance = null;
        updateScreenState();
        unload("unformed");
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel serverLevel) {
            serverLevel.getServer().execute(this::updateTickSubscription);
        }
    }

    @Override
    public void onUnload() {
        alerts.clear();
        DatacenterFloorNetwork.detached(this);
        releaseVram(); // 0.6.6: an unloaded router must not keep its terabytes locked
        super.onUnload();
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    protected void updateTickSubscription() {
        if (isFormed()) {
            this.tickSubs = subscribeServerTick(this.tickSubs, this::tick);
        } else if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    /**
     * 0.6.5 · the deployment tick, strict slot identity + cold start.
     *
     * <ol>
     * <li>pause / maintenance gates (unchanged);</li>
     * <li>the deployment slot's own weights decide the model — the tag on the module is the
     * contract; pre-0.6.5 weights (no tag) are Qwen 9187 Pro-Max-Ultra; a domain-mismatched or
     * unknown id refuses with OOM instead of silently redeploying another model;</li>
     * <li>a cold start (weights present but not resident) charges a LOADING progress bar sized
     * by the model's VRAM volume — the model is not resident and provides no inference until the
     * bar completes; losing power, pulling the card or changing the weights resets the progress;</li>
     * <li>with the load complete the model is resident: ONLINE, billed CWU/t per tick.</li>
     * </ol>
     */
    protected void tick() {
        if (!isFormed() || getLevel() == null || getLevel().isClientSide()) {
            return;
        }
        updateScreenState();
        if (!recipeLogic.isWorkingEnabled()) {
            // 0.6.6: 停机 takes the model out of memory and gives its terabytes back; switching
            // the cabinet on again pays the full cold start before the model is resident.
            if (!loadedModelId.isEmpty() || !reservedVramRacks.isEmpty()) {
                evict();
            }
            setState(State.PAUSED);
            return;
        }
        if (maintenance != null && maintenance.getNumMaintenanceProblems() > 0) {
            setState(State.MAINTENANCE);
            return;
        }
        AIModelDefinition model = modelInSlot();
        if (model == null) {
            unload("empty");
            return;
        }
        // 0.6.5: a powered-down cabinet evicts the resident model and resets the cold-start
        // progress — after a power loss the next deployment pays the full load bar again.
        if (!hasPower()) {
            unload("no_power");
            this.lastVramTb = deploymentTerabytes();
            setState(State.EVICTED);
            return;
        }
        // Pulled card, pulled module or a dark memory cabinet evicts the model immediately.
        int required = deploymentTerabytes();
        // 0.6.6: reserve the footprint for real (防双花). The reservation is re-booked whenever
        // the demand changes (a LoRA card pushed in or pulled out, DeepThink toggled) and
        // re-taken after it was lost; a pool whose remainder is too small answers with OOM.
        if (reservedTerabytes() != required && !VramLedger.acquire(this, required)) {
            if (!loadedModelId.isEmpty()) {
                unload("oom");
            } else {
                setState(State.OOM);
            }
            this.lastVramTb = required;
            return;
        }
        // VRAM is decided before compute: a job that does not fit can never load, so OOM is the
        // final answer rather than a transient LOADING state.
        int cwu = model.billedCwuPerTick();
        if (poolCwu() < cwu) {
            if (!loadedModelId.isEmpty()) {
                unload("no_compute");
            } else {
                setState(State.LOADING);
            }
            this.lastVramTb = required;
            return;
        }
        // 0.6.5 cold start: VRAM and compute both fit but the weights are not resident yet.
        // The load runs on a progress bar sized by the model's VRAM volume; until it completes
        // the model is not resident and no inference is served (isInferenceOnline == false).
        // 0.6.8: compressed KV Cache in the fluid hatches doubles as the cold-start reserve —
        // every mB the loading model drinks advances one extra tick (持续推理吞吐).
        if (loadedModelId.isEmpty()) {
            if (loadProgressTicks < loadTotalTicks(model)) {
                int drank = drainCompressedKvCache(
                        Math.min(loadTotalTicks(model) - loadProgressTicks - 1, COMPRESSED_DRAIN_BUDGET));
                this.loadProgressTicks += KvCacheRating.loadTicksAdvanced(1, drank);
                setState(State.LOADING);
                return;
            }
            // The cold start finished this tick: the weights are resident from now on.
        }
        // Everything checks out: the model is resident.
        this.loadedModelId = model.id().toString();
        this.lastVramTb = required;
        this.lastCwu = cwu;
        setState(State.ONLINE);
        // 0.6.6: a backdoored LoRA leaks power while the model is resident (额外耗电). The leak
        // only drains what the cabinet has — the backdoor never breaks or blows up anything.
        long leak = backdoorEUt();
        if (leak > 0) {
            IEnergyContainer energy = getEnergyContainer();
            if (energy != null) {
                energy.removeEnergy(Math.min(leak, energy.getEnergyStored()));
            }
        }
        // 0.6.8: a resident model serving long-context inference exhales hot KV Cache through
        // the optional fluid export hatch. No hatch — the cache vents; a full hatch — the
        // router holds. Old structures never notice either way.
        exhaleKvCache();
    }

    /**
     * 0.6.5 · ticks the LOADING cold start takes for {@code model}: sized by the model's VRAM
     * volume (one tick per 0.5 TB, 20 s for the 16 TB Qwen, 128 s for the 64 TB Pro), floor of
     * 20 ticks so even a tiny model shows the bar.
     */
    public static int loadTotalTicks(AIModelDefinition model) {
        if (model == null) {
            return MIN_LOAD_TICKS;
        }
        return Math.max(MIN_LOAD_TICKS, model.vramTerabytes() * 2);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.8 · KV Cache thermal fluid: the exhaust of long-context inference //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** Max compressed KV Cache mB a loading model drinks per tick (the cold-start budget). */
    public static final int COMPRESSED_DRAIN_BUDGET = 4;

    /** Lifetime hot KV Cache the router has pushed into its export hatch (display). */
    @Persisted
    @DescSynced
    protected long kvCacheExhaledMb = 0;

    /** Lifetime hot KV Cache (mB) this router has pushed into an export hatch. */
    public long getKvCacheExhaledMb() {
        return kvCacheExhaledMb;
    }

    /**
     * The hot KV Cache one resident tick produces: {@link KvCacheRating#BASE_MB_PER_TICK} mB/t,
     * doubled while DeepThink is charged (long context keeps twice the attention state).
     */
    public int kvCacheProductionMbPerTick() {
        return KvCacheRating.productionMbPerTick(deepThink);
    }

    /**
     * Pushes this tick's hot KV Cache production into the first fluid <b>export</b> hatch of the
     * structure. Without one the production vents (排空 — old structures stay untouched); with a
     * full hatch the router simply holds (nothing throttles, nothing breaks).
     */
    protected void exhaleKvCache() {
        int produced = kvCacheProductionMbPerTick();
        for (var part : getParts()) {
            if (!(part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine hatch)) {
                continue;
            }
            // Direction lives in the part definition's registry id (GTCEu has no public IO getter
            // on the hatch itself): GTCEu 7.4 names its fluid hatches <tier>_output_hatch /
            // <tier>_input_hatch, so only an output hatch may receive the exhaust.
            String path = hatch.getDefinition().getId().getPath();
            if (!path.endsWith("output_hatch")) {
                continue;
            }
            var fluid = HyperClusterFluids.KV_CACHE_THERMAL.getFluid(produced);
            // fillInternal: the machine-side insert. An export hatch's capability-level fill()
            // is IO-gated against outside producers — exactly the same contract as the input
            // hatches' drainInternal in the pretraining cluster.
            int filled = hatch.tank.fillInternal(fluid,
                    net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0) {
                this.kvCacheExhaledMb += filled;
                return;
            }
        }
    }

    /**
     * Drinks up to {@code budget} mB of compressed KV Cache from the fluid hatches (the
     * cold-start reserve). Only stacks of the compressed fluid are touched.
     */
    protected int drainCompressedKvCache(int budget) {
        if (budget <= 0) {
            return 0;
        }
        for (var part : getParts()) {
            if (!(part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine hatch)) {
                continue;
            }
            for (int slot = 0; slot < hatch.tank.getTanks(); slot++) {
                var fluid = hatch.tank.getFluidInTank(slot);
                if (fluid.isEmpty() ||
                        !KvCacheRating.isCompressedKvCache(
                                fluid.getFluid().builtInRegistryHolder().key().location().toString())) {
                    continue;
                }
                int want = Math.min(budget, fluid.getAmount());
                var drained = hatch.tank.drainInternal(
                        new net.minecraftforge.fluids.FluidStack(fluid.getFluid(), want),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    return drained.getAmount();
                }
            }
        }
        return 0;
    }

    /** Takes the model out of memory (kept on disk: the weights item stays in its slot). */
    public void unload(String reason) {
        // 0.6.6: every eviction — OOM, no power, no compute, card pulled, structure torn down —
        // hands the reserved terabytes straight back to the cabinets.
        evict();
        setState(switch (reason) {
            case "oom" -> State.OOM;
            case "no_compute", "no_power" -> State.EVICTED;
            case "unformed", "empty" -> State.EMPTY;
            default -> State.EVICTED;
        });
    }

    /** Clears the residency (model id, load progress, CWU) and releases the VRAM reservation. */
    protected void evict() {
        this.loadedModelId = "";
        this.lastCwu = 0;
        this.loadProgressTicks = 0;
        releaseVram();
    }

    protected void setState(State next) {
        if (this.state != next) {
            State previous = this.state;
            this.state = next;
            updateRenderState();
            playStateCues(previous, next);
        }
    }

    /**
     * 0.6.3 · one-shots tied to routing state changes.
     *
     * <ul>
     * <li>{@code rack_click} — a blade/HBM/weight module was pushed in or pulled out, or the
     * routing state flipped (loading ↔ online ↔ evicted).</li>
     * <li>{@code terminal_alert} — the routed job hit OOM or lost its compute feed (503-style
     * congestion), throttled to one cue per {@value #SOUND_THROTTLE} ticks per machine so a
     * flapping cluster cannot spam the mix.</li>
     * </ul>
     */
    protected void playStateCues(State previous, State next) {
        if (getLevel() == null || getLevel().isClientSide()) {
            return;
        }
        boolean rackEvent = next == State.LOADING || next == State.ONLINE || next == State.EVICTED;
        if (rackEvent) {
            HyperClusterSounds.RACK_CLICK.playOnServer(getLevel(), getPos(), 0.7F, 1.0F);
        }
        if (next == State.OOM || next == State.EVICTED) {
            this.lastAlertTick = MachineAlerts.play(getLevel(), getPos(), this.lastAlertTick,
                    getOffsetTimer());
        }
    }

    /** 0.6.3 · clicking cue when hardware moves through the deployment or LoRA slots. */
    @Override
    public void onHardwareChanged() {
        if (getLevel() == null || getLevel().isClientSide()) {
            return;
        }
        HyperClusterSounds.RACK_CLICK.playOnServer(getLevel(), getPos(), 0.7F, 1.0F);
    }

    @Override
    public void onMachineRemoved() {
        releaseVram(); // 0.6.6: 拆毁 releases immediately
        clearInventory(modelSlot);
        clearInventory(loraSlot);
    }

    protected void updateRenderState() {
        MachineRenderState renderState = getRenderState();
        RecipeLogic.Status target = state == State.ONLINE ? RecipeLogic.Status.WORKING :
                RecipeLogic.Status.IDLE;
        if (renderState.hasProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS) &&
                renderState.getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != target) {
            setRenderState(renderState.setValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS, target));
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // UI //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public IItemHandlerModifiable legacyHardwareInventory() {
        return legacyHardware;
    }

    @Override
    public String hardwareSlotKey(int slot) {
        return "hypercluster.machine.moe_router_rack." + (slot == 0 ? "model_slot" : "lora_slot");
    }

    @Override
    public Widget createUIWidget() {
        String uiKey = "hypercluster.machine.moe_router_rack.";
        WidgetGroup controls = MachineUi.multiblockControls(18);
        ToggleButtonWidget deepThinkToggle = new ToggleButtonWidget(14, 0, 18, 18,
                GuiTextures.BUTTON_BATCH, this::isDeepThink, this::setDeepThink);
        deepThinkToggle.setHoverTooltips(Component.translatable(uiKey + "deepthink.tooltip"));
        controls.addWidget(deepThinkToggle);
        // 0.6.3: the manual "show the display" switch for the floating 6×6 screen, placed right
        // of the 18 px DeepThink toggle with generous clearance (MachineUiTests requires ≥3 px).
        ToggleButtonWidget screenToggle = new ToggleButtonWidget(36, 0, 18, 18,
                GuiTextures.BUTTON_POWER, this::isShowScreen, this::setShowScreen);
        screenToggle.setHoverTooltips(Component.translatable(uiKey + "screen.tooltip"));
        controls.addWidget(screenToggle);
        // 0.6.5: the old "cycle local model" button is gone. The deployed model is whatever
        // open-weight module sits in the deployment slot — the UI only shows its identity and
        // the cold-start/load progress.
        var label = new TextTexture(uiKey + "model_line").setWidth(109)
                .setType(TextTexture.TextType.ROLL_ALWAYS).setDropShadow(false).setColor(0xff1d252b);
        controls.addWidget(new ButtonWidget(60, 0, 115, 18, new GuiTextureGroup(GuiTextures.BUTTON, label),
                click -> {}));
        return MachineUi.multiblockPage(this, controls);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        String uiKey = "hypercluster.machine.moe_router_rack.";
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(recipeLogic.isWorkingEnabled(), state == State.ONLINE)
                .setWorkingStatusKeys("gtceu.multiblock.idling", "gtceu.multiblock.work_paused",
                        uiKey + "online")
                .addCustom(lines -> {
                    if (!isFormed()) {
                        return;
                    }
                    lines.add(Component.translatable(uiKey + "diagnostics", alerts.size(), lastDiagnosis.message()));
                    AIModelDefinition model = modelInSlot();
                    if (model != null) {
                        lines.add(Component.translatable(uiKey + (model == loadedModel() ? "model_line" : "selected"),
                                Component.translatable(model.displayKey()).withStyle(ChatFormatting.AQUA))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    // 0.6.6: what this router really holds vs. what the room still has free.
                    lines.add(Component.translatable(uiKey + "vram",
                            Component.literal(String.valueOf(reservedTerabytes())).withStyle(ChatFormatting.GREEN),
                            Component.literal(String.valueOf(VramLedger.poolFreeFor(this)))
                                    .withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "compute",
                            Component.literal(String.valueOf(lastCwu)).withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(poolCwu())).withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    // 0.6.8: the KV Cache exhaust — what the resident model breathed out.
                    lines.add(Component.translatable(uiKey + "kv",
                            Component.literal(String.valueOf(kvCacheProductionMbPerTick()))
                                    .withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(kvCacheExhaledMb))
                                    .withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    // 0.6.6: which cards actually ride on this model, and what the red team made of it.
                    if (!installedLoraCards().isEmpty()) {
                        lines.add(Component.translatable(uiKey + "lora",
                                Component.literal(String.valueOf(getLoraCount())).withStyle(ChatFormatting.AQUA),
                                Component.literal(String.valueOf(getInertLoraCount())).withStyle(ChatFormatting.GRAY))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    if (model != null) {
                        int cert = deployedCertification();
                        lines.add(Component.translatable(uiKey + "cert",
                                Component.translatable(OpenWeightModuleItem.certKey(cert))
                                        .withStyle(OpenWeightModuleItem.certColor(cert)))
                                .withStyle(ChatFormatting.GRAY));
                        // 0.6.8 · the weight-quality flags of the resident deployment.
                        if (deployedWatermarked()) {
                            // 告警: the provider's watermark is inside the weights.
                            lines.add(Component.translatable(uiKey + "watermark")
                                    .withStyle(ChatFormatting.RED));
                        }
                        if (deployedOverfitLevel() > 0) {
                            lines.add(Component.translatable(uiKey + "overfit",
                                    String.valueOf(deployedOverfitLevel())).withStyle(ChatFormatting.RED));
                        }
                        if (deployedBalanced()) {
                            lines.add(Component.translatable(uiKey + "balanced")
                                    .withStyle(ChatFormatting.GREEN));
                        }
                        if (deployedGrpoLevel() > 0) {
                            lines.add(Component.translatable(uiKey + "grpo",
                                    String.valueOf(deployedGrpoLevel()))
                                    .withStyle(ChatFormatting.LIGHT_PURPLE));
                        }
                    }
                    if (backdoorEUt() > 0) {
                        lines.add(Component.translatable(uiKey + "backdoor", backdoorEUt())
                                .withStyle(ChatFormatting.RED));
                    }
                    if (deepThink) {
                        lines.add(Component.translatable(uiKey + "deepthink.on")
                                .withStyle(ChatFormatting.GOLD));
                    }
                    if (state != State.ONLINE) {
                        lines.add(Component
                                .translatable(uiKey + "state." + state.name().toLowerCase(Locale.ROOT))
                                .withStyle(ChatFormatting.RED));
                    }
                })
                .addWorkingStatusLine();
    }

    @Override
    public void animateTick(RandomSource random) {
        super.animateTick(random);
        if (getRenderState().getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != RecipeLogic.Status.WORKING) {
            return;
        }
        dev.hypercluster.common.machine.datacenter.VentParticles.emit(getLevel(), random, getPos(),
                getFrontFacing(), 1.0, 2);
    }
}
