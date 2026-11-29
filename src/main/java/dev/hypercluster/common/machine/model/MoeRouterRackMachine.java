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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.CombinedInvWrapper;
import net.minecraftforge.items.wrapper.RangedWrapper;

import dev.hypercluster.common.data.HyperClusterSounds;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.datacenter.DatacenterFloorNetwork;
import dev.hypercluster.common.machine.datacenter.DatacenterHardwareHatchMachine;
import dev.hypercluster.common.machine.datacenter.DatacenterOpticalNetwork;
import dev.hypercluster.common.machine.datacenter.IvInferenceHatchMachine;
import dev.hypercluster.common.machine.datacenter.ShutdownDiagnosis;
import dev.hypercluster.common.machine.datacenter.VramRating;
import dev.hypercluster.common.machine.datacenter.VramStorageRackMachine;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;
import dev.hypercluster.common.sound.MachineAlerts;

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
 */
public class MoeRouterRackMachine extends WorkableElectricMultiblockMachine
                                  implements IMachineLife, DatacenterHardwareHatchMachine.HardwareHost,
                                  IOpticalComputationProvider {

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

    /** 0.6.3: stamp of the last terminal_alert cue, throttled by {@link MachineAlerts}. */
    protected long lastAlertTick = MachineAlerts.NEVER;

    private final Map<IvInferenceHatchMachine, ShutdownDiagnosis> alerts = new HashMap<>();
    private ShutdownDiagnosis lastDiagnosis = ShutdownDiagnosis.NONE;

    public MoeRouterRackMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
        this.modelSlot = DatacenterHardwareHatchMachine.componentSlots(1);
        this.modelSlot.setFilter(stack -> stack.is(HyperClusterItems.OPEN_WEIGHT_MODULE.get()));
        this.loraSlot = DatacenterHardwareHatchMachine.componentSlots(LORA_SLOTS);
        this.loraSlot.setFilter(stack -> stack.is(HyperClusterItems.MINING_LORA_CARD.get()) ||
                stack.is(HyperClusterItems.CHEMICAL_LORA_CARD.get()));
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

    public void setDeepThink(boolean value) {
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

    public void setShowScreen(boolean value) {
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
        return isFormed() && state == State.ONLINE && hasPower() && model != null && model == modelInSlot() &&
                VramRating.fits(poolTerabytes(), requiredTerabytes());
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

    /** LoRA cards currently inserted. */
    public int getLoraCount() {
        var slots = hardwareInventory();
        int count = 0;
        for (int i = 1; i <= LORA_SLOTS; i++) {
            if (!DatacenterHardwareHatchMachine.installedStack(slots, i).isEmpty()) {
                count++;
            }
        }
        return count;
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
        return model.vramFor(getLoraCount(), deepThink && model.has(AIModelDefinition.Trait.DEEP_THINK));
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
            this.lastVramTb = model.vramForQuantized(getLoraCount(),
                    deepThink && model.has(AIModelDefinition.Trait.DEEP_THINK), deployedQuant());
            setState(State.EVICTED);
            return;
        }
        // Pulled card, pulled module or a dark memory cabinet evicts the model immediately.
        int required = model.vramForQuantized(getLoraCount(),
                deepThink && model.has(AIModelDefinition.Trait.DEEP_THINK), deployedQuant());
        int pool = poolTerabytes();
        if (!VramRating.fits(pool, required)) {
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
        if (loadedModelId.isEmpty()) {
            if (loadProgressTicks < loadTotalTicks(model)) {
                this.loadProgressTicks++;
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

    /** Takes the model out of memory (kept on disk: the weights item stays in its slot). */
    public void unload(String reason) {
        this.loadedModelId = "";
        this.lastCwu = 0;
        this.loadProgressTicks = 0;
        setState(switch (reason) {
            case "oom" -> State.OOM;
            case "no_compute", "no_power" -> State.EVICTED;
            case "unformed", "empty" -> State.EMPTY;
            default -> State.EVICTED;
        });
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
                    lines.add(Component.translatable(uiKey + "vram",
                            Component.literal(String.valueOf(requiredTerabytes())).withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(poolTerabytes())).withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "compute",
                            Component.literal(String.valueOf(lastCwu)).withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(poolCwu())).withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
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
