package dev.hypercluster.common.machine.training;

import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationReceiver;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.widget.SlotWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import dev.hypercluster.common.cloud.CloudPricing;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.item.CredentialCardItem;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.MachineUi;
import dev.hypercluster.common.machine.datacenter.DatacenterOpticalNetwork;
import dev.hypercluster.common.machine.datacenter.LiquidCooledComputeRackMachine;

import java.util.Locale;
import java.util.UUID;

import javax.annotation.Nullable;

/**
 * 0.6 · cloud compute offload node ({@code hypercluster:cloud_offload_node}).
 *
 * <p>
 * The economic bridge that closes the loop "open-source datacenter feeds the closed-source API":
 * an LuV optical part attached to a {@link LiquidCooledComputeRackMachine}'s structure, carrying a
 * player's {@code hypercluster:api_credential_card}. Every tick it <b>really rents</b>
 * {@link TrainingRating#OFFLOAD_MAX_CWUT}-capped CWU/t out of the host rack's spare optical
 * computation and pays the bound player's cloud account integer Tokens at
 * {@code CWU/t × (Tier III PUE / room PUE)} — a cooler room earns more for the same silicon.
 *
 * <p>
 * <b>Strict anti-double-spend.</b> The rented CWU/t is a real allocation in the host rack's
 * same-tick budget ({@code requestCWUt(..., simulate=false)}), so a research station or a
 * pretraining cluster consuming the same rack in the same tick can only ever get the remainder.
 * Real allocations are released at the end of the tick by the rack's own budget window; nothing
 * is cached here, so a cut cable, a coolant loss, a structure break or a chunk reload all stop
 * the payout on the very next tick.
 */
public class CloudOffloadNodeMachine extends MultiblockPartMachine implements IMachineLife {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            CloudOffloadNodeMachine.class, MultiblockPartMachine.MANAGED_FIELD_HOLDER);

    /** Credential card slot: which cloud account the payout goes to. */
    @Persisted
    protected final com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler credentialSlot;

    /** CWU/t actually rented on the last settled tick. */
    @Persisted
    @DescSynced
    protected int rentedCWUt = 0;
    /** Tokens paid on the last settled tick. */
    @Persisted
    @DescSynced
    protected long lastPayout = 0;
    /** Lifetime Tokens this node has paid out. */
    @Persisted
    @DescSynced
    protected long lifetimeTokens = 0;
    /** Lifetime CWU/t·ticks rented. */
    @Persisted
    @DescSynced
    protected long lifetimeCwuTicks = 0;
    /** 0.6.6 — Tokens the last tick's outward API serving paid (0 when no certified model serves). */
    @Persisted
    @DescSynced
    protected long lastApiTokens = 0;
    /** 0.6.6 — the certification grade currently serving the API (0 = none). */
    @Persisted
    @DescSynced
    protected int servingCertification = dev.hypercluster.common.item.OpenWeightModuleItem.CERT_NONE;
    /** Why the node is not renting right now. */
    @DescSynced
    protected String idleReason = "no_credential";

    @javax.annotation.Nullable
    protected TickableSubscription tickSubs;

    public CloudOffloadNodeMachine(IMachineBlockEntity holder, Object... args) {
        super(holder);
        this.credentialSlot = new com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler(1);
        this.credentialSlot.setFilter(stack -> stack.is(HyperClusterItems.API_CREDENTIAL_CARD.get()));
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Lifecycle //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void addedToController(com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController controller) {
        super.addedToController(controller);
        this.tickSubs = subscribeServerTick(this.tickSubs, this::tick);
    }

    @Override
    public void removedFromController(com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController controller) {
        super.removedFromController(controller);
        stopRenting("detached");
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        stopRenting("unloaded");
        if (this.tickSubs != null) {
            this.tickSubs.unsubscribe();
            this.tickSubs = null;
        }
    }

    @Override
    public boolean shouldOpenUI(Player player, InteractionHand hand, BlockHitResult hit) {
        return true;
    }

    public com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler getCredentialSlot() {
        return credentialSlot;
    }

    public int getRentedCWUt() {
        return rentedCWUt;
    }

    public long getLastPayout() {
        return lastPayout;
    }

    public long getLifetimeTokens() {
        return lifetimeTokens;
    }

    /** 0.6.6 — Tokens the last tick's outward API serving paid (0 when nothing serves). */
    public long getLastApiTokens() {
        return lastApiTokens;
    }

    /** 0.6.6 — the certification grade currently serving the API (0 = none). */
    public int getServingCertification() {
        return servingCertification;
    }

    public String getIdleReason() {
        return idleReason;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // The rental tick //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    protected void tick() {
        if (getLevel() == null || getLevel().isClientSide() || !isFormed()) {
            stopRenting("unformed");
            return;
        }
        UUID owner = CredentialCardItem.owner(credentialSlot.getStackInSlot(0));
        if (owner == null) {
            stopRenting("no_credential");
            return;
        }
        LiquidCooledComputeRackMachine host = hostRack();
        if (host == null) {
            stopRenting("no_host");
            return;
        }
        IOpticalComputationProvider link = hostReceiver();
        if (link == null) {
            stopRenting("no_link");
            return;
        }
        // Rent for real: a real allocation is booked in the host's same-tick budget, so no other
        // consumer of this tick can be handed the same CWU/t.
        int available = link.requestCWUt(TrainingRating.OFFLOAD_MAX_CWUT, true);
        // 0.6.6: a certified model resident in the room serves outside callers (API 出口). Its
        // traffic needs compute like any rental, so the serving share is held back first.
        int certification = bestCertification(host);
        int serving = certification > OpenWeightModuleItem.CERT_NONE ? CloudPricing.API_SERVING_CWUT : 0;
        if (serving > 0 && link.requestCWUt(serving, true) < serving) {
            serving = 0;
        }
        int rentable = TrainingRating.rentableCWUt(available - serving, TrainingRating.OFFLOAD_MAX_CWUT);
        if (rentable <= 0 && serving <= 0) {
            stopRenting("no_computation");
            return;
        }
        int granted = rentable > 0 ? link.requestCWUt(rentable, false) : 0;
        int served = serving > 0 ? link.requestCWUt(serving, false) : 0;
        if (granted <= 0 && served <= 0) {
            stopRenting("no_computation");
            return;
        }
        this.rentedCWUt = granted;
        this.lifetimeCwuTicks += granted;
        this.servingCertification = served > 0 ? certification : OpenWeightModuleItem.CERT_NONE;
        // 0.6.6: the unit price follows the model's red-team certification (等级越高单价越高).
        long payout = TrainingRating.offloadTokensPerTick(granted, host.getPUE(), certification);
        this.lastPayout = payout;
        this.lastApiTokens = served > 0 ? CloudPricing.apiTokensPerTick(certification) : 0L;
        this.lifetimeTokens += payout + lastApiTokens;
        this.idleReason = "renting";
        if (getLevel() instanceof ServerLevel serverLevel) {
            CloudTokenLedger.getOrCreate(serverLevel).credit(owner, payout + lastApiTokens);
        }
    }

    /**
     * 0.6.6 · the best red-team certification among the models the room has resident and serving
     * (A > B > C); {@value OpenWeightModuleItem#CERT_NONE} when no certified model is online.
     */
    protected int bestCertification(LiquidCooledComputeRackMachine host) {
        int best = OpenWeightModuleItem.CERT_NONE;
        for (var router : DatacenterOpticalNetwork.modelRouters(host)) {
            if (router.isInferenceOnline()) {
                best = Math.max(best, router.deployedCertification());
            }
        }
        return best;
    }

    protected void stopRenting(String reason) {
        this.rentedCWUt = 0;
        this.lastPayout = 0;
        this.lastApiTokens = 0;
        this.servingCertification = OpenWeightModuleItem.CERT_NONE;
        this.idleReason = reason;
    }

    /** The host liquid rack this node is a part of, or null. */
    @Nullable
    protected LiquidCooledComputeRackMachine hostRack() {
        for (var controller : getControllers()) {
            if (controller instanceof LiquidCooledComputeRackMachine rack) {
                return rack;
            }
        }
        return null;
    }

    /** The optical receiver feeding this node (a computation reception hatch on the same frame). */
    @Nullable
    protected IOpticalComputationProvider hostReceiver() {
        for (var controller : getControllers()) {
            for (var part : controller.getParts()) {
                if (part != this && part instanceof IOpticalComputationReceiver receiver) {
                    IOpticalComputationProvider provider = receiver.getComputationProvider();
                    if (provider != null) {
                        return provider;
                    }
                }
            }
        }
        return null;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // UI //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public Widget createUIWidget() {
        String uiKey = "hypercluster.machine.cloud_offload_node.";
        WidgetGroup group = MachineUi.panel(190, 96);
        group.addWidget(MachineUi.label(14, 16, 88, uiKey + "label.credential"));
        SlotWidget slot = new SlotWidget(credentialSlot, 0, 12, 30, true, true);
        slot.setBackground(GuiTextures.SLOT);
        slot.setHoverTooltips(Component.translatable(uiKey + "credential_slot"));
        group.addWidget(slot);
        group.addWidget(MachineUi.display(108, 16, 74, 74, GuiTextures.DISPLAY,
                MachineUi.statusText(getLevel().isClientSide, lines -> {
                    lines.add(Component.translatable(uiKey + "renting",
                            Component.literal(String.valueOf(rentedCWUt)).withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "payout",
                            Component.literal(String.format(Locale.ROOT, "%,d", lastPayout))
                                    .withStyle(ChatFormatting.GOLD))
                            .withStyle(ChatFormatting.GRAY));
                    // 0.6.6: outward API serving by the room's certified model.
                    if (servingCertification > dev.hypercluster.common.item.OpenWeightModuleItem.CERT_NONE) {
                        lines.add(Component.translatable(uiKey + "api",
                                Component.literal(String.format(Locale.ROOT, "%,d", lastApiTokens))
                                        .withStyle(ChatFormatting.GOLD),
                                Component.translatable(dev.hypercluster.common.item.OpenWeightModuleItem
                                        .certKey(servingCertification))
                                        .withStyle(dev.hypercluster.common.item.OpenWeightModuleItem
                                                .certColor(servingCertification)))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    lines.add(Component.translatable(uiKey + "lifetime",
                            Component.literal(String.format(Locale.ROOT, "%,d", lifetimeTokens))
                                    .withStyle(ChatFormatting.GOLD))
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable(uiKey + "reason." + idleReason)
                            .withStyle(("renting".equals(idleReason) || "standby".equals(idleReason)) ?
                                    ChatFormatting.GREEN : ChatFormatting.RED));
                }).setCenter(true)));
        return group;
    }

    @Override
    public void onMachineRemoved() {
        clearInventory(credentialSlot);
    }
}
