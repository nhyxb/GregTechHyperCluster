package dev.hypercluster.common.machine.training;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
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

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.item.SyntheticDatasetItem;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.MultiblockItemBuses;
import dev.hypercluster.common.machine.datacenter.DatacenterFloorNetwork;
import dev.hypercluster.common.machine.datacenter.DatacenterOpticalNetwork;
import dev.hypercluster.common.machine.datacenter.LiquidDatacenterRating;
import dev.hypercluster.common.machine.datacenter.VramConsumer;
import dev.hypercluster.common.machine.datacenter.VramLedger;
import dev.hypercluster.common.machine.datacenter.VramStorageRackMachine;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

/**
 * 0.6 · tensor pretraining cluster ({@code hypercluster:tensor_pretraining_cluster}).
 *
 * <p>
 * A 7×6×7 stepped computing cluster: a heavy casing base, a waisted mid-section with large
 * see-through glass core windows around a visible compute core column, and a heat-dissipation
 * ring beam on top; the controller sits on the <b>second layer front</b> for comfortable
 * eye-height access.
 *
 * <p>
 * <b>The run contract</b> (see {@link TrainingRating}):
 *
 * <ul>
 * <li><b>Inputs.</b> LuV power ({@value TrainingRating#TRAINING_EU_T} EU/t), a live
 * {@value TrainingRating#TRAINING_CWUT} CWU/t through the room floor or an optical pipe, distilled water coolant
 * ({@value TrainingRating#COOLANT_PER_TICK} mB/t) and one high-purity domain dataset in the
 * item import bus. A run takes {@value TrainingRating#BASE_TRAINING_TICKS} ticks.</li>
 * <li><b>VRAM gate (OOM).</b> The job declares a VRAM requirement; a cluster whose host racks
 * bring less than that online <b>refuses to start</b> with an explicit OOM reason instead of
 * degrading.</li>
 * <li><b>Checkpoints.</b> Every {@value TrainingRating#CHECKPOINT_EVERY_PERCENT}% of progress a
 * checkpoint lands in NBT, so a reload resumes from it.</li>
 * <li><b>UPS cover.</b> A running {@link UpsPowerArrayMachine} in range lends
 * {@value TrainingRating#UPS_DISCHARGE_EU_T} EU/t when the grid browns out. Inside the 60 s
 * window the run survives and resumes from its last checkpoint; when no UPS covers the loss —
 * or the buffer runs dry — the unsaved progress is cleared.</li>
 * <li><b>Export.</b> A completed run mints one {@code hypercluster:open_weight_module} carrying
 * the domain, precision and training version in the item export bus.</li>
 * </ul>
 *
 * <p>
 * <b>No double-dip.</b> The CWU/t a run pulls is a real allocation against the host rack's
 * same-tick budget, so an offload node renting the same rack in the same tick cannot rent the
 * same computation twice.
 *
 * <p>
 * <b>0.6.6 · no double-spend of memory either.</b> A run now <b>reserves</b> its TB in the
 * connected memory cabinets for as long as it runs ({@link VramLedger}): two clusters (or a
 * cluster and a MoE router) sharing one pool can no longer both start on the same terabytes.
 * Pausing, tearing down, finishing or losing the structure releases the reservation at once;
 * losing memory mid-run (cabinet dark, modules pulled) is an OOM that falls back to the last
 * checkpoint.
 *
 * <p>
 * <b>0.6.8 · GRPO self-play and the domain mix.</b> The cluster now accepts two more kinds of
 * feedstock in its import bus:
 *
 * <ul>
 * <li><b>Synthetic distillation data</b> (watermarked or scrubbed) trains at <b>double speed</b>
 * — the shortcut of distilling from a closed-source model. Watermarked feedstock stamps
 * {@code hc_watermark} onto the exported module: weaker deployed bonus and a red alert on the
 * router. The scrubbed variant is the safe fast lane.</li>
 * <li><b>An open-weight module for a GRPO self-play round</b> (post-training reinforcement):
 * the cluster plays the model against itself, reserving the same VRAM and drinking the same
 * CWU/t as a training run; the module comes back with one more persisted reinforcement level
 * (up to {@value GrpoPlan#MAX_LEVEL}), raising its deployed inference-bonus ceiling.</li>
 * </ul>
 *
 * <p>
 * The cluster also records the domain of every dataset run in a sliding window
 * ({@link DomainMix}): a single-domain streak stamps an overfitting penalty on the exported
 * module; a window that has seen all four domains stamps the balanced bonus instead.
 */
public class TensorPretrainingClusterMachine extends WorkableElectricMultiblockMachine
                                             implements IMachineLife, VramConsumer {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            TensorPretrainingClusterMachine.class, WorkableElectricMultiblockMachine.MANAGED_FIELD_HOLDER);

    /** Why a run cannot start (or why the active run stalled). */
    public enum RunState {
        IDLE,
        NO_DATASET,
        NO_MODEL,
        NO_COMPUTATION,
        OOM,
        NO_COOLANT,
        LOW_POWER,
        NO_POWER_CHECKPOINT_LOST,
        TRAINING,
        GRPO_CAPPED,
        OUTPUT_BLOCKED,
        PAUSED
    }

    /**
     * VRAM a training job needs (TB) since 0.6.1: the cluster memory pool must hold 96 TB, i.e.
     * two full LuV memory racks (4 × 16 TB each).
     */
    public static final int JOB_VRAM = dev.hypercluster.common.machine.datacenter.VramRating.TRAINING_JOB_TB;

    // Old controller input is drained first when upgrading existing worlds.
    @Persisted
    protected final CustomItemStackHandler datasetSlot;

    // Persisted run state (the checkpoint contract lives here).
    @Persisted
    @DescSynced
    protected int progressTicks = 0;
    @Persisted
    @DescSynced
    protected int totalTicks = TrainingRating.BASE_TRAINING_TICKS;
    @Persisted
    @DescSynced
    protected int checkpointPercent = 0;
    @Persisted
    @DescSynced
    protected boolean running = false;
    @Persisted
    protected boolean outputPending;
    @Persisted
    @DescSynced
    protected String domain = "";
    /** 0.6.5 — the model id the current (or last) run trained; exported onto the module NBT. */
    @Persisted
    @DescSynced
    protected String trainedModelId = "";
    @Persisted
    @DescSynced
    protected int completedRuns = 0;
    /** True while the run is being carried by UPS cover instead of the grid. */
    @Persisted
    @DescSynced
    protected boolean onBackupPower = false;
    /**
     * 0.6.8 · the packed domain window of the last {@link DomainMix#WINDOW} completed dataset
     * runs (three bits each, newest at the low end).
     */
    @Persisted
    @DescSynced
    protected long domainWindow = DomainMix.EMPTY;
    /** 0.6.8 · true while the active run is a GRPO self-play round (dataset runs are false). */
    @Persisted
    @DescSynced
    protected boolean grpoRound = false;
    /**
     * 0.6.8 · the module a GRPO round is (or was) reinforcing, kept from round start to export:
     * the round consumed the import bus's copy, and the reinforced weights are minted from here.
     */
    @Persisted
    protected net.minecraft.world.item.ItemStack grpoModule = net.minecraft.world.item.ItemStack.EMPTY;
    /** 0.6.8 · completed GRPO self-play rounds (display counter). */
    @Persisted
    @DescSynced
    protected int completedGrpoRounds = 0;
    /** 0.6.8 · the feedstock of the active (or last) run: {@code none}/{@code synthetic}. */
    @Persisted
    @DescSynced
    protected boolean syntheticFeed = false;
    /** 0.6.8 · true when the active (or last) run fed watermarked synthetic data. */
    @Persisted
    @DescSynced
    protected boolean syntheticWatermarked = false;

    @DescSynced
    protected RunState state = RunState.IDLE;
    @DescSynced
    protected double progressPercent = 0;

    protected int jobVram = JOB_VRAM;
    /**
     * 0.6.6 · mirror of the memory cabinets this cluster reserved from, so the reservation can be
     * released even after the structure broke. Written only by {@link VramLedger}.
     */
    @Persisted
    protected final List<BlockPos> reservedVramRacks = new ArrayList<>();
    @javax.annotation.Nullable
    protected IMaintenanceMachine maintenance;
    @javax.annotation.Nullable
    protected TickableSubscription tickSubs;

    private int recheckCountdown = 1;

    public TensorPretrainingClusterMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
        this.datasetSlot = new CustomItemStackHandler(1);
        // 0.6.6: every domain's high-purity dataset trains (mining, chemical, metallurgy, assembly).
        // 0.6.8: so do the distilled synthetic datasets, and an open-weight module starts a GRPO
        // self-play round instead of a dataset run.
        this.datasetSlot.setFilter(stack -> TelemetryDomain.isDataset(stack) ||
                SyntheticDatasetItem.isSynthetic(stack) ||
                stack.is(HyperClusterItems.OPEN_WEIGHT_MODULE.get()));
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Accessors //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public RunState getState() {
        return state;
    }

    public boolean isRunning() {
        return running;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public int getTotalTicks() {
        return totalTicks;
    }

    public int getCheckpointPercent() {
        return checkpointPercent;
    }

    public double getProgressPercent() {
        return running && totalTicks > 0 ? Math.min(100.0, progressTicks * 100.0 / totalTicks) : progressPercent;
    }

    public String getDomain() {
        return domain;
    }

    /** 0.6.5 — the model id the current (or last) run trains; exported onto the module NBT. */
    public String getTrainedModelId() {
        return trainedModelId;
    }

    public int getCompletedRuns() {
        return completedRuns;
    }

    public boolean isOnBackupPower() {
        return onBackupPower;
    }

    /** 0.6.8 · the packed domain window of the last completed dataset runs. */
    public long getDomainWindow() {
        return domainWindow;
    }

    /** 0.6.8 · how many distinct domains the window currently remembers. */
    public int getWindowDistinctDomains() {
        return DomainMix.distinctDomains(domainWindow);
    }

    /** 0.6.8 · true while the active run is a GRPO self-play round. */
    public boolean isGrpoRound() {
        return grpoRound;
    }

    /** 0.6.8 · completed GRPO self-play rounds so far. */
    public int getCompletedGrpoRounds() {
        return completedGrpoRounds;
    }

    /** 0.6.8 · true when the active (or last) run fed distilled synthetic data. */
    public boolean isSyntheticFeed() {
        return syntheticFeed;
    }

    /** 0.6.8 · true when the active (or last) run fed watermarked synthetic data. */
    public boolean isSyntheticWatermarked() {
        return syntheticWatermarked;
    }

    /**
     * 0.6.5 — the VRAM the current (or next) run occupies: scaled by the selected model
     * (体量差异化), floored at the 96 TB training gate. {@code setJobVram} still forces an
     * explicit override (tests, datapack tweaks).
     */
    public int getJobVram() {
        AIModelDefinition model = TrainingRating.trainingModelOfCircuit(selectedCircuit());
        return model == null ? jobVram : TrainingRating.scaledJobVram(model);
    }

    public void setJobVram(int vram) {
        this.jobVram = Math.max(0, vram);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 · VRAM reservation (防双花) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * TB the run must hold: while running, the footprint of the model being trained (the import
     * bus circuit may change under a running job without resizing it); while idle, the next job's.
     */
    public int requiredVram() {
        AIModelDefinition model = running ? AIModels.catalog().get(trainedModelId) : null;
        return model != null ? TrainingRating.scaledJobVram(model) : getJobVram();
    }

    /** TB this cluster currently has reserved across its connected memory cabinets. */
    public int reservedTerabytes() {
        return VramLedger.heldBy(this);
    }

    @Override
    public int vramDemandTb() {
        return reservedVramRacks.isEmpty() ? 0 : requiredVram();
    }

    @Override
    public int vramReservedTb() {
        return reservedTerabytes();
    }

    @Override
    public List<BlockPos> reservedVramRacks() {
        return reservedVramRacks;
    }

    /** Gives every reserved terabyte back to the cabinets (停机 / 拆毁 / 完成). */
    protected void releaseVram() {
        VramLedger.release(this);
    }

    /**
     * 0.6.6 · the run lost memory it had reserved (cabinet went dark, modules were pulled, the
     * room changed). Nothing degrades silently: the run stops, rolls back to its last checkpoint
     * and reports OOM until the terabytes can be reserved again.
     */
    protected void abortForOom() {
        releaseVram();
        this.progressTicks = savedProgressTicks();
        this.progressPercent = Math.min(100.0, progressTicks * 100.0 / totalTicks);
        this.onBackupPower = false;
        this.running = false;
        this.state = RunState.OOM;
        updateRenderState();
    }

    public boolean hasUpsCover() {
        return findCoveringUps() != null;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Structure lifecycle //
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
        this.recheckCountdown = 1;
        updateTickSubscription();
        updateRenderState();
    }

    @Override
    public void onStructureInvalid() {
        DatacenterFloorNetwork.detached(this);
        super.onStructureInvalid();
        this.maintenance = null;
        if (running && !outputPending) {
            failRun(false); // a broken structure loses the unsaved progress, checkpoints survive
        }
        updateRenderState();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            serverLevel.getServer().execute(this::updateTickSubscription);
        }
    }

    @Override
    public void onUnload() {
        DatacenterFloorNetwork.detached(this);
        releaseVram(); // 0.6.6: an unloaded cluster must not keep its terabytes locked
        super.onUnload();
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    @Override
    public void onMachineRemoved() {
        releaseVram(); // 0.6.6: 拆毁 releases immediately
        IMachineLife.super.onMachineRemoved();
    }

    protected void updateTickSubscription() {
        if (isFormed()) {
            this.tickSubs = subscribeServerTick(this.tickSubs, this::tick);
        } else if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Every-tick contract //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    protected void tick() {
        if (!isFormed() || getLevel() == null || getLevel().isClientSide()) {
            return;
        }
        if (--this.recheckCountdown <= 0) {
            rescanUpsCover();
            this.recheckCountdown = 40;
        }
        if (outputPending) {
            finishRun();
        } else if (running) {
            stepRun();
        } else {
            tryStartRun();
        }
        updateRenderState();
    }

    /**
     * The start gate, in order: pause, dataset, maintenance, VRAM (OOM), coolant, CWU/t, power.
     * A gate that fails records why and starts nothing — never a degraded silent run.
     */
    /**
     * 0.6.5 · the pretraining start gate, in order: pause, dataset, model selection, maintenance,
     * VRAM (OOM), coolant, CWU/t, power.
     *
     * <p>
     * <b>0.6.5 model selection.</b> The import bus's programmed circuit (1–5) selects which open
     * model this run trains (1=Qwen 9187 Pro-Max-Ultra, 2=DeepSeek-V6767 Flash, 3=DeepSeek-V6767
     * Pro, 4=GLM-2333 Flash, 5=GLM-2333 Max); circuit #1 (the default) matches the pre-0.6.5
     * behaviour. The run is scaled by the model's VRAM volume (see
     * {@link TrainingRating#scaledTrainingTicks}/{@link TrainingRating#scaledTrainingCWUt}), and
     * the exported module carries the model id in NBT (0.6.5 model identity).
     *
     * <p>
     * A gate that fails records why and starts nothing — never a degraded silent run.
     */
    protected void tryStartRun() {
        if (!recipeLogic.isWorkingEnabled()) {
            state = RunState.PAUSED;
            return;
        }
        ItemStack feedstock = dataset(true);
        if (feedstock.isEmpty()) {
            state = RunState.NO_DATASET;
            return;
        }
        boolean grpo = feedstock.is(HyperClusterItems.OPEN_WEIGHT_MODULE.get());
        AIModelDefinition model;
        if (grpo) {
            // 0.6.8 · GRPO self-play: the module's own model id is the contract; the circuit is
            // ignored. Unknown or closed-source ids refuse (never a silent reroute).
            model = AIModels.catalog().get(OpenWeightModuleItem.modelId(feedstock));
            if (model == null || !model.isLocal()) {
                state = RunState.NO_MODEL;
                return;
            }
            if (!GrpoPlan.canReinforce(OpenWeightModuleItem.grpo(feedstock))) {
                state = RunState.GRPO_CAPPED;
                return;
            }
        } else {
            int circuit = selectedCircuit();
            model = TrainingRating.trainingModelOfCircuit(circuit);
            if (model == null) {
                state = RunState.NO_MODEL;
                return;
            }
        }
        if (maintenance != null && maintenance.getNumMaintenanceProblems() > 0) {
            state = RunState.LOW_POWER;
            return;
        }
        // VRAM gate: an oversized job refuses to start (OOM) instead of degrading silently.
        // 0.6.5: the job's VRAM scales with the trained model (体量差异化), floor at 96 TB.
        // 0.6.6: the gate asks the ledger — what is left once every other consumer's reservation
        // is booked (防双花). 0.6.8: a GRPO round reserves the same footprint.
        int need = grpo ? GrpoPlan.roundVram(model) : requiredVram();
        if (VramLedger.headroomFor(this) < need) {
            state = RunState.OOM;
            return;
        }
        if (!hasCoolant()) {
            state = RunState.NO_COOLANT;
            return;
        }
        if (!hasComputation()) {
            state = RunState.NO_COMPUTATION;
            return;
        }
        if (!hasPower(scaledPower())) {
            state = RunState.LOW_POWER;
            return;
        }
        // 0.6.6: really take the terabytes out of the connected cabinets. Same tick as the
        // headroom check, so this can only be short if a cabinet changed in between.
        if (!VramLedger.acquire(this, need)) {
            state = RunState.OOM;
            return;
        }
        this.trainedModelId = model.id().toString();
        // Scale the run to the model's size (体量差异化): a 64 TB model trains 4x the 16 TB base.
        this.totalTicks = grpo ? GrpoPlan.roundTicks(model) : scaledDatasetTicks(model, feedstock);
        // GRPO rounds are short self-play passes: no checkpoints, no resume halfway.
        this.checkpointPercent = grpo ? 0 : this.checkpointPercent;
        // Resume from the persisted checkpoint instead of restarting a half-done run.
        this.progressTicks = savedProgressTicks();
        this.running = true;
        this.onBackupPower = false;
        this.grpoRound = grpo;
        this.syntheticFeed = !grpo && SyntheticDatasetItem.isSynthetic(feedstock);
        this.syntheticWatermarked = this.syntheticFeed && SyntheticDatasetItem.isWatermarked(feedstock);
        if (grpo) {
            // The round consumes the module now and mints the reinforced copy at export.
            this.grpoModule = dataset(false).copy();
            this.domain = OpenWeightModuleItem.domain(this.grpoModule);
            this.state = RunState.TRAINING;
        } else {
            TelemetryDomain trained = syntheticFeed ? SyntheticDatasetItem.domain(feedstock) :
                    TelemetryDomain.ofDataset(feedstock);
            this.domain = trained == null ? TrainingRating.DOMAIN_MINING : trained.id();
            this.state = RunState.TRAINING;
            dataset(false);
        }
        updateRenderState();
    }

    /**
     * 0.6.8 · ticks one dataset run takes: the model-scaled base run, halved for distilled
     * synthetic feedstock — the whole point of distilling from a closed-source model.
     */
    protected int scaledDatasetTicks(AIModelDefinition model, ItemStack feedstock) {
        int ticks = TrainingRating.scaledTrainingTicks(model);
        return SyntheticDatasetItem.isSynthetic(feedstock) ? Math.max(1, ticks / 2) : ticks;
    }

    /**
     * 0.6.5 — the model a run trains, from the import buses' programmed circuits: 1 (or no
     * circuit) = Qwen, 2 = DeepSeek Flash, 3 = DeepSeek Pro, 4 = GLM Flash, 5 = GLM Max;
     * other configurations refuse to start. The controller has no ghost slot of its own — the
     * circuit rides the import bus (IHasCircuitSlot lives on ItemBusPartMachine, not here).
     */
    protected int selectedCircuit() {
        int busConfig = MultiblockItemBuses.circuitConfig(this);
        return busConfig > 0 ? busConfig : 1;
    }

    /** Test-visible read of the effective circuit selection (ghost slot or import bus). */
    public int selectedCircuitForTest() {
        return selectedCircuit();
    }

    /** Ticks already covered by the persisted checkpoint (0 for a fresh run). */
    protected int savedProgressTicks() {
        return totalTicks - TrainingRating.remainingTicks(totalTicks, checkpointPercent);
    }

    /** One training tick: pay, verify the feed, step, checkpoint on the milestone, maybe finish. */
    protected void stepRun() {
        if (!recipeLogic.isWorkingEnabled()) {
            state = RunState.PAUSED;
            // 0.6.6: 停机 gives the terabytes back. Whoever takes them meanwhile may leave this
            // run waiting in OOM when it is switched on again — first come, first served.
            releaseVram();
            return;
        }
        // 0.6.6: hold the reservation for the whole run. A cabinet that went dark, lost modules
        // or was reserved by somebody else while we were paused leaves the run short — an OOM.
        int need = requiredVram();
        if (vramReservedTb() < need && !VramLedger.acquire(this, need)) {
            abortForOom();
            return;
        }
        if (!payPower()) {
            failRun(true);
            return;
        }
        // 0.6.5: the run bills the scaled CWU/t of the model it trains (体量差异化).
        int demand = scaledCWUt();
        if (!hasCoolant() ||
                DatacenterOpticalNetwork.request(this, demand, false) < demand ||
                !drainCoolant()) {
            failRun(true);
            return;
        }
        int before = progressTicks;
        progressTicks++;
        this.progressPercent = Math.min(100.0, progressTicks * 100.0 / totalTicks);
        // 0.6.8: GRPO self-play rounds are short — no checkpoint writes, no resume halfway.
        if (!grpoRound && TrainingRating.crossesCheckpoint(before, progressTicks, totalTicks)) {
            this.checkpointPercent = TrainingRating.checkpointPercent(progressTicks, totalTicks);
        }
        if (progressTicks >= totalTicks) {
            // The weights are written out: the memory they occupied is free from this tick on,
            // even if the export bus is jammed and the module has to wait.
            this.outputPending = true;
            releaseVram();
            finishRun();
            return;
        }
        this.state = RunState.TRAINING;
    }

    /** Grid power first, UPS cover second; sets {@link #onBackupPower}. */
    protected boolean payPower() {
        IEnergyContainer energy = getEnergyContainer();
        long draw = scaledPower();
        if (energy != null && energy.getEnergyStored() >= draw) {
            energy.removeEnergy(draw);
            if (onBackupPower) {
                onBackupPower = false;
                UpsPowerArrayMachine ups = findCoveringUps();
                if (ups != null) {
                    ups.notifyGridRestored();
                }
            }
            return true;
        }
        UpsPowerArrayMachine ups = findCoveringUps();
        if (ups != null && ups.discharge(draw) >= draw) {
            onBackupPower = true;
            return true;
        }
        return false;
    }

    /**
     * 0.6.5 — the EU/t draw of the current job: the base LuV draw scaled by the trained model's
     * VRAM volume (a 32 TB model pulls twice the 16 TB baseline), floored at the base draw.
     */
    protected long scaledPower() {
        AIModelDefinition model = AIModels.catalog().get(trainedModelId);
        if (model == null) {
            return TrainingRating.TRAINING_EU_T;
        }
        return Math.max(TrainingRating.TRAINING_EU_T,
                Math.round(TrainingRating.TRAINING_EU_T * model.vramTerabytes() / 16.0));
    }

    /**
     * A fault ends the running tick sequence. The run always rolls back to its last checkpoint
     * (that is the whole point of the checkpoint contract); what differs is whether the run keeps
     * going. With a UPS still covering the cluster the run survives on battery; without cover it
     * stops and must be restarted, which resumes from the same checkpoint.
     */
    protected void failRun(boolean allowRescue) {
        this.progressTicks = savedProgressTicks();
        this.progressPercent = Math.min(100.0, progressTicks * 100.0 / totalTicks);
        if (allowRescue && findCoveringUps() != null) {
            this.onBackupPower = true;
            this.state = RunState.TRAINING; // still stepping, carried by the battery bank
            return;
        }
        this.onBackupPower = false;
        this.running = false;
        this.state = RunState.NO_POWER_CHECKPOINT_LOST;
        releaseVram(); // 0.6.6: a stopped run holds no memory
        updateRenderState();
    }

    /** Export the completed checkpoint exactly once. A full bus leaves the checkpoint intact. */
    protected void finishRun() {
        ItemStack module;
        TelemetryDomain trainedDomain = null;
        if (grpoRound) {
            // 0.6.8 · a GRPO round exports the same weights, one reinforcement level higher.
            // Idempotent across retries: grpoModule keeps its pre-round level until export lands.
            module = OpenWeightModuleItem.reinforce(grpoModule);
        } else {
            module = OpenWeightModuleItem.create(
                    new ItemStack(HyperClusterItems.OPEN_WEIGHT_MODULE.get()), domain,
                    TrainingRating.PRECISION, TrainingRating.moduleVersion(100), completedRuns + 1,
                    trainedModelId);
            // 0.6.8 · the weight-quality stamps: watermark contamination from unscrubbed
            // synthetic feedstock, then the domain-mix verdict (balanced wins, overfit loses).
            trainedDomain = TelemetryDomain.byId(domain);
            if (syntheticWatermarked) {
                module = OpenWeightModuleItem.markWatermarked(module);
            }
            module = DomainMix.verdictAfter(domainWindow, trainedDomain).applyTo(module);
        }
        if (!MultiblockItemBuses.export(this, module, false)) {
            this.state = RunState.OUTPUT_BLOCKED;
            return;
        }
        if (grpoRound) {
            this.completedGrpoRounds++;
            this.grpoModule = net.minecraft.world.item.ItemStack.EMPTY;
        } else {
            // The window only advances once the export really landed — a jammed bus retries
            // the very same verdict, never a double push.
            this.domainWindow = DomainMix.push(domainWindow, trainedDomain);
            this.completedRuns++;
        }
        this.outputPending = false;
        this.running = false;
        this.grpoRound = false;
        this.syntheticFeed = false;
        this.syntheticWatermarked = false;
        this.progressTicks = 0;
        this.checkpointPercent = 0;
        this.progressPercent = 0;
        this.onBackupPower = false;
        this.state = RunState.IDLE;
        updateRenderState();
    }

    private ItemStack dataset(boolean simulate) {
        if (!datasetSlot.getStackInSlot(0).isEmpty()) {
            return datasetSlot.extractItem(0, 1, simulate);
        }
        // 0.6.8 · datasets, distilled synthetic data and GRPO modules all ride the import bus.
        return MultiblockItemBuses.take(this, stack -> TelemetryDomain.isDataset(stack) ||
                SyntheticDatasetItem.isSynthetic(stack) ||
                stack.is(HyperClusterItems.OPEN_WEIGHT_MODULE.get()), 1, simulate);
    }

    public int hostVramCapacity() {
        return DatacenterOpticalNetwork.memoryRacks(this).stream()
                .mapToInt(VramStorageRackMachine::getTerabytesOnline).sum();
    }

    /** 0.6.5 — the CWU/t this cluster's job drinks: scaled by the trained model's VRAM volume. */
    protected int scaledCWUt() {
        return TrainingRating.scaledTrainingCWUt(AIModels.catalog().get(trainedModelId));
    }

    protected boolean hasComputation() {
        int demand = scaledCWUt();
        return DatacenterOpticalNetwork.request(this, demand, true) >= demand;
    }

    protected boolean hasCoolant() {
        for (var part : getParts()) {
            if (part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine hatch) {
                for (int slot = 0; slot < hatch.tank.getTanks(); slot++) {
                    var fluid = hatch.tank.getFluidInTank(slot);
                    if (!fluid.isEmpty() &&
                            fluid.getAmount() >= TrainingRating.COOLANT_PER_TICK &&
                            LiquidDatacenterRating.coolantEfficiency(
                                    fluid.getFluid().builtInRegistryHolder().key().location().toString()) > 0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    protected boolean drainCoolant() {
        for (var part : getParts()) {
            if (part instanceof com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine hatch) {
                for (int slot = 0; slot < hatch.tank.getTanks(); slot++) {
                    var fluid = hatch.tank.getFluidInTank(slot);
                    if (fluid.isEmpty() || fluid.getAmount() < TrainingRating.COOLANT_PER_TICK) {
                        continue;
                    }
                    if (LiquidDatacenterRating.coolantEfficiency(
                            fluid.getFluid().builtInRegistryHolder().key().location().toString()) <= 0) {
                        continue;
                    }
                    // drainInternal(stack, ...): the machine drinks from its own INPUT hatch, which
                    // is not a capability-level fluid sink (see LiquidCooledComputeRackMachine).
                    var drained = hatch.tank.drainInternal(
                            new net.minecraftforge.fluids.FluidStack(fluid.getFluid(),
                                    TrainingRating.COOLANT_PER_TICK),
                            net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    protected boolean hasPower(long eut) {
        IEnergyContainer energy = getEnergyContainer();
        return energy != null && energy.getEnergyStored() >= eut;
    }

    /** The nearest UPS array that can still cover a brownout, or null. */
    @Nullable
    public UpsPowerArrayMachine findCoveringUps() {
        if (getLevel() == null) {
            return null;
        }
        int r = TrainingRating.UPS_RANGE;
        for (BlockPos pos : BlockPos.betweenClosed(getPos().offset(-r, -r, -r), getPos().offset(r, r, r))) {
            BlockEntity be = getLevel().getBlockEntity(pos);
            if (be instanceof com.gregtechceu.gtceu.api.machine.IMachineBlockEntity machineBE &&
                    machineBE.getMetaMachine() instanceof UpsPowerArrayMachine ups && ups.canProtect()) {
                return ups;
            }
        }
        return null;
    }

    /** Re-evaluates UPS cover (called by a UPS array on structure/state flips). */
    public void rescanUpsCover() {
        if (!running || outputPending) {
            return;
        }
        if (onBackupPower && findCoveringUps() == null) {
            failRun(false); // the batteries ran dry mid-brownout
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Render state, UI, ambience //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    protected void updateRenderState() {
        MachineRenderState renderState = getRenderState();
        RecipeLogic.Status target = outputPending ? RecipeLogic.Status.WAITING :
                running ? RecipeLogic.Status.WORKING : RecipeLogic.Status.IDLE;
        if (renderState.hasProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS) &&
                renderState.getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != target) {
            setRenderState(renderState.setValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS, target));
        }
    }

    @Override
    public Widget createUIWidget() {
        return MachineUi.multiblockPage(this, MachineUi.multiblockControls(1));
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        String uiKey = "hypercluster.machine.tensor_pretraining_cluster.";
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(recipeLogic.isWorkingEnabled(), running && !outputPending)
                .setWorkingStatusKeys("gtceu.multiblock.idling", "gtceu.multiblock.work_paused",
                        uiKey + "training")
                .addCustom(lines -> {
                    if (!isFormed()) {
                        return;
                    }
                    // 0.6.5: which open model the next run trains (the import bus circuit decides).
                    AIModelDefinition selected = TrainingRating.trainingModelOfCircuit(selectedCircuit());
                    if (selected != null) {
                        lines.add(Component.translatable(uiKey + "model",
                                Component.translatable(selected.displayKey()).withStyle(ChatFormatting.AQUA))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    // 0.6.8 · the domain mix (anti-overfitting) and the GRPO round counter.
                    int distinct = DomainMix.distinctDomains(domainWindow);
                    lines.add(Component.translatable(uiKey + "domains",
                            Component.literal(String.valueOf(distinct))
                                    .withStyle(distinct >= DomainMix.BALANCED_DISTINCT ?
                                            ChatFormatting.GREEN : ChatFormatting.AQUA),
                            Component.literal(String.valueOf(DomainMix.headStreak(domainWindow)))
                                    .withStyle(DomainMix.overfitLevel(domainWindow) > 0 ?
                                            ChatFormatting.RED : ChatFormatting.GRAY))
                            .withStyle(ChatFormatting.GRAY));
                    if (completedGrpoRounds > 0 || grpoRound) {
                        lines.add(Component.translatable(uiKey + "grpo",
                                Component.literal(String.valueOf(completedGrpoRounds))
                                        .withStyle(ChatFormatting.LIGHT_PURPLE))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    if (syntheticFeed) {
                        lines.add(Component.translatable(
                                uiKey + (syntheticWatermarked ? "feed.watermarked" : "feed.synthetic"))
                                .withStyle(syntheticWatermarked ? ChatFormatting.RED : ChatFormatting.GREEN));
                    }
                    lines.add(Component.translatable(uiKey + "progress",
                            Component.literal(String.format(Locale.ROOT, "%.1f%%", getProgressPercent()))
                                    .withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(getCheckpointPercent()))
                                    .withStyle(ChatFormatting.YELLOW))
                            .withStyle(ChatFormatting.GRAY));
                    // 0.6.6: what this run really holds vs. what the room still has free.
                    lines.add(Component.translatable(uiKey + "vram",
                            Component.literal(String.valueOf(requiredVram())).withStyle(ChatFormatting.AQUA),
                            Component.literal(String.valueOf(reservedTerabytes())).withStyle(ChatFormatting.GREEN))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "vram_free",
                            Component.literal(String.valueOf(VramLedger.poolFreeFor(this)))
                                    .withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "ups",
                            Component.translatable(uiKey + (hasUpsCover() ? "ups.covered" : "ups.bare"))
                                    .withStyle(hasUpsCover() ? ChatFormatting.GREEN : ChatFormatting.RED))
                            .withStyle(ChatFormatting.GRAY));
                    if (state != RunState.TRAINING && state != RunState.IDLE) {
                        lines.add(Component.translatable(uiKey + "state." + state.name().toLowerCase(Locale.ROOT))
                                .withStyle(ChatFormatting.RED));
                    }
                    if (onBackupPower) {
                        lines.add(Component.translatable(uiKey + "backup").withStyle(ChatFormatting.GOLD));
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
        Direction back = getFrontFacing().getOpposite();
        for (int i = 0; i < 3; i++) {
            BlockPos cell = getPos().above(2 + random.nextInt(3)).relative(back, 3);
            double x = cell.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
            double y = cell.getY() + random.nextDouble();
            double z = cell.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
            getLevel().addParticle(random.nextBoolean() ? net.minecraft.core.particles.ParticleTypes.END_ROD :
                    net.minecraft.core.particles.ParticleTypes.SCRAPE,
                    x, y, z, 0.0, 0.08 + random.nextDouble() * 0.05, 0.0);
        }
    }
}
