package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockDisplayText;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.HighPurityDatasetItem;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.logic.LoraEngravingRecipeLogic;
import dev.hypercluster.common.model.AIModelDefinition.Family;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * The LoRA engraving chamber: a suspended engraving head projecting a beam onto the filter stage.
 *
 * <p>
 * <b>0.6.5 · quantisation.</b> The chamber also hosts the FP16 → INT8 → INT4 weight-quantise
 * recipes; {@link #findWeightTemplate} / {@link #stampQuantizedWeights} back the identity stamp.
 *
 * <p>
 * <b>0.6.6 · the LoRA bay.</b> Three contracts a plain GT recipe cannot express are written onto
 * the output at settlement by {@link LoraEngravingRecipeLogic}:
 *
 * <ul>
 * <li><b>Family and rank.</b> Two settings on the chamber ({@link #engraveFamily()} /
 * {@link #engraveRank()}, cycle buttons) decide what every card engraved here carries: the
 * open-weight family it takes effect on, and its rank (低 / 中 / 高阶 — a higher rank is a
 * stronger by-product bonus for more VRAM).</li>
 * <li><b>Poison propagates.</b> A batch engraved from a dataset that mixes poisoned samples hands
 * the card a controllable backdoor; it is up to the red team to clean the data first.</li>
 * <li><b>Merge.</b> {@value #MERGE_RECIPE} fuses two same-family, same-rank cards of different
 * domains into one merged card (see {@link LoraCardItem#merge}). The pair is validated before
 * any input is consumed.</li>
 * </ul>
 */
public class LoraEngravingChamberMachine extends WorkableElectricMultiblockMachine {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            LoraEngravingChamberMachine.class, WorkableElectricMultiblockMachine.MANAGED_FIELD_HOLDER);

    /** Recipe id path of the merge recipe. */
    public static final String MERGE_RECIPE = "merge_lora_cards";

    private static final String ENGRAVE_PREFIX = "engrave_";
    private static final String LORA_SUFFIX = "_lora_card";

    /** 0.6.6 — the open-weight family every card engraved here is bound to. */
    @Persisted
    @DescSynced
    protected int engraveFamily = Family.QWEN.ordinal();
    /** 0.6.6 — the rank (阶数) every card engraved here gets. */
    @Persisted
    @DescSynced
    protected int engraveRank = LoraCardItem.RANK_LOW;
    /**
     * 0.6.6 — the contract of the merge in progress ({@link LoraCardItem#encode}); {@code ""}
     * when none. Persisted so a merge interrupted by a save/reload still stamps its output.
     */
    @Persisted
    protected String pendingMerge = "";
    /** 0.6.6 — the batch being engraved consumes a dataset that mixes poisoned samples. */
    @Persisted
    protected boolean pendingBackdoor = false;

    public LoraEngravingChamberMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new LoraEngravingRecipeLogic(this);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 · Engraving settings //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** The family cards engraved here are bound to. */
    public Family engraveFamily() {
        Family[] families = Family.values();
        return families[Math.floorMod(engraveFamily, families.length)];
    }

    /** The rank cards engraved here get ({@value LoraCardItem#RANK_LOW}..{@value LoraCardItem#RANK_HIGH}). */
    public int engraveRank() {
        return Math.max(LoraCardItem.RANK_LOW, Math.min(LoraCardItem.RANK_HIGH, engraveRank));
    }

    /**
     * 0.6.7 · server-only. Both settings are persisted and synced — LDLib replays the cycle
     * button's press callback on the client as well, and a client-side write would be reverted by
     * the next sync packet while showing the operator a family the batch never used.
     */
    public void setEngraveFamily(Family family) {
        if (isRemote()) {
            return;
        }
        this.engraveFamily = family.ordinal();
    }

    /** Qwen → DeepSeek → GLM → Qwen. */
    public void cycleEngraveFamily() {
        if (isRemote()) {
            return;
        }
        this.engraveFamily = (engraveFamily().ordinal() + 1) % Family.values().length;
    }

    public void setEngraveRank(int rank) {
        if (isRemote()) {
            return;
        }
        this.engraveRank = Math.max(LoraCardItem.RANK_LOW, Math.min(LoraCardItem.RANK_HIGH, rank));
    }

    /** Low → mid → high → low. */
    public void cycleEngraveRank() {
        if (isRemote()) {
            return;
        }
        this.engraveRank = engraveRank() >= LoraCardItem.RANK_HIGH ? LoraCardItem.RANK_LOW : engraveRank() + 1;
    }

    /** True while the batch in progress is engraved from poisoned samples. */
    public boolean isPendingBackdoor() {
        return pendingBackdoor;
    }

    /** The contract of the merge in progress ({@link LoraCardItem#encode}), or {@code ""}. */
    public String pendingMerge() {
        return pendingMerge;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 · Batch contracts, captured before the inputs are consumed //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Snapshots what the batch about to start will engrave: the poisoned flag of the dataset it
     * consumes, or the pair of cards a merge fuses. A merge without a valid pair is refused here,
     * i.e. before any input is taken.
     */
    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (recipe != null && recipe.id != null && HyperCluster.MOD_ID.equals(recipe.id.getNamespace())) {
            // GT prefixes the type path into the id: compare the name, not the path.
            String name = RecipeIds.name(recipe.id);
            if (MERGE_RECIPE.equals(name)) {
                ItemStack merged = firstMergePair();
                if (merged.isEmpty()) {
                    return false;
                }
                this.pendingMerge = LoraCardItem.encode(merged);
            } else {
                TelemetryDomain domain = engravedDomain(name);
                this.pendingBackdoor = domain != null && importsHoldPoisonedDataset(domain);
            }
        }
        return super.beforeWorking(recipe);
    }

    /**
     * Writes this batch's contract onto the card it just exported. A fresh output is the first
     * untagged stack of the recipe's output item in an export bus; exactly one unit is swapped.
     */
    public void stampLoraOutputs(@Nullable GTRecipe finished, boolean backdoor, String merge) {
        if (finished == null || finished.id == null ||
                !HyperCluster.MOD_ID.equals(finished.id.getNamespace())) {
            return;
        }
        String name = RecipeIds.name(finished.id);
        if (MERGE_RECIPE.equals(name)) {
            ItemStack merged = LoraCardItem.decode(merge);
            if (!merged.isEmpty()) {
                MultiblockItemBuses.swapFreshExport(this, merged.getItem(), merged);
            }
            return;
        }
        TelemetryDomain domain = engravedDomain(name);
        if (domain != null) {
            MultiblockItemBuses.swapFreshExport(this, domain.loraCard(), LoraCardItem
                    .stamp(new ItemStack(domain.loraCard()), engraveFamily(), engraveRank(), List.of(domain.id()),
                            backdoor));
        }
    }

    /** True for the chamber's engraving recipes ({@code engrave_<domain>_lora_card}). */
    public static boolean isEngraveRecipe(String path) {
        return engravedDomain(path) != null;
    }

    /** The domain an engraving recipe id path produces the LoRA card of, or {@code null}. */
    @Nullable
    public static TelemetryDomain engravedDomain(String path) {
        if (path == null || !path.startsWith(ENGRAVE_PREFIX) || !path.endsWith(LORA_SUFFIX)) {
            return null;
        }
        return TelemetryDomain.byId(path.substring(ENGRAVE_PREFIX.length(), path.length() - LORA_SUFFIX.length()));
    }

    /**
     * The merged card a merge started from this bus would make: vanilla takes the <b>first two</b>
     * LoRA cards in bus / slot order, so exactly that pair has to qualify (see
     * {@link LoraCardItem#merge}). {@code EMPTY} when fewer than two cards are imported or the
     * pair does not qualify.
     */
    public ItemStack firstMergePair() {
        List<ItemStack> cards = importedLoraCards();
        return cards.size() < 2 ? ItemStack.EMPTY : LoraCardItem.merge(cards.get(0), cards.get(1));
    }

    /** Every LoRA card stack in the import buses, in bus / slot order (copies, never live stacks). */
    public List<ItemStack> importedLoraCards() {
        List<ItemStack> cards = new ArrayList<>();
        for (ItemStack stack : MultiblockItemBuses.imports(this)) {
            if (stack.getItem() instanceof LoraCardItem) {
                // A copy: the merge diff compares a snapshot against the post-consumption bus, and
                // an inventory may hand out its live stack.
                cards.add(stack.copy());
            }
        }
        return cards;
    }

    /**
     * After vanilla consumed a merge's inputs, re-derives the two cards it actually took (the
     * multiset difference of the imported cards before and after) and books the merged card they
     * make. With several import buses vanilla's handler order can differ from bus / slot order;
     * this keeps the booked pair equal to the consumed one. A consumed pair that does not qualify
     * leaves the pair validated before the batch in place.
     */
    public void captureMergeInputs(List<ItemStack> before) {
        Map<String, Integer> remaining = new HashMap<>();
        for (ItemStack stack : importedLoraCards()) {
            remaining.merge(LoraCardItem.encode(stack), stack.getCount(), Integer::sum);
        }
        List<String> consumed = new ArrayList<>();
        for (ItemStack stack : before) {
            String spec = LoraCardItem.encode(stack);
            int left = remaining.getOrDefault(spec, 0);
            for (int unit = 0; unit < stack.getCount(); unit++) {
                if (left > 0) {
                    left--;
                } else {
                    consumed.add(spec);
                }
            }
            remaining.put(spec, left);
        }
        if (consumed.size() == 2) {
            ItemStack merged = LoraCardItem.merge(LoraCardItem.decode(consumed.get(0)),
                    LoraCardItem.decode(consumed.get(1)));
            if (!merged.isEmpty()) {
                this.pendingMerge = LoraCardItem.encode(merged);
            }
        }
    }

    /** True when an import bus holds the domain's dataset flagged as poisoned. */
    protected boolean importsHoldPoisonedDataset(TelemetryDomain domain) {
        for (ItemStack stack : MultiblockItemBuses.imports(this)) {
            if (stack.is(domain.dataset()) && HighPurityDatasetItem.isPoisoned(stack)) {
                return true;
            }
        }
        return false;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.5 · quantisation support //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** Projects a beam from the suspended engraving head onto the filter stage. */
    @Override
    public void animateTick(RandomSource random) {
        super.animateTick(random);
        if (getRenderState().getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != RecipeLogic.Status.WORKING) {
            return;
        }
        // The two open blocks below the head end at the top face of the filter stage.
        for (int i = 0; i < 3; i++) {
            double x = getPos().getX() + 0.5 + (random.nextDouble() - 0.5) * 0.16;
            double y = getPos().getY() - 0.1 - random.nextDouble() * 1.8;
            double z = getPos().getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.16;
            // Both vanilla glow providers scale the supplied speed by 0.01.
            getLevel().addParticle(random.nextBoolean() ? ParticleTypes.SCRAPE : ParticleTypes.WAX_ON,
                    x, y, z, 0.0, -10.0, 0.0);
        }
    }

    /**
     * The open-weight module still sitting in the machine's import slots (the source a
     * quantise recipe clones its identity from), or {@link ItemStack#EMPTY}.
     */
    public ItemStack findWeightTemplate() {
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return ItemStack.EMPTY;
        }
        for (var handlerList : capabilities.getOrDefault(IO.IN, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv) {
                    for (int slot = 0; slot < inv.getSlots(); slot++) {
                        ItemStack stack = inv.getStackInSlot(slot);
                        if (stack.getItem() instanceof OpenWeightModuleItem) {
                            return stack;
                        }
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** 0.6.5 — every open-weight module the chamber just exported (for the quantise stamp). */
    public java.util.List<ItemStack> exportedWeightModules() {
        java.util.List<ItemStack> found = new ArrayList<>();
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return found;
        }
        for (var handlerList : capabilities.getOrDefault(IO.OUT, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv) {
                    for (int slot = 0; slot < inv.getSlots(); slot++) {
                        ItemStack stack = inv.getStackInSlot(slot);
                        if (stack.getItem() instanceof OpenWeightModuleItem) {
                            found.add(stack);
                        }
                    }
                }
            }
        }
        return found;
    }

    /**
     * 0.6.5 — stamps {@code target} (the recipe's quant level) onto every open-weight module in
     * the export slots, cloning {@code template}'s identity first (one-way ladder, see
     * {@link dev.hypercluster.common.data.QuantizePlan}).
     */
    public void stampQuantizedWeights(ItemStack template, String target) {
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return;
        }
        for (var handlerList : capabilities.getOrDefault(IO.OUT, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (!(handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv)) {
                    continue;
                }
                for (int slot = 0; slot < inv.getSlots(); slot++) {
                    ItemStack stack = inv.getStackInSlot(slot);
                    if (stack.getItem() instanceof OpenWeightModuleItem) {
                        inv.setStackInSlot(slot, OpenWeightModuleItem.quantize(
                                OpenWeightModuleItem.cloneIdentity(template, stack), target));
                    }
                }
            }
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // UI: status page plus the two engraving settings //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public Widget createUIWidget() {
        String uiKey = "hypercluster.machine.lora_engraving_chamber.";
        WidgetGroup controls = MachineUi.multiblockControls(18);
        // Two 89 px buttons with a 4 px gap inside the 182 px control row.
        controls.addWidget(MachineUi.button(0, 0, 89,
                () -> Component.translatable(uiKey + "family", Component.translatable(engraveFamily().displayKey())),
                uiKey + "family.tooltip", this::cycleEngraveFamily));
        controls.addWidget(MachineUi.button(93, 0, 89,
                () -> Component.translatable(uiKey + "rank",
                        Component.translatable(LoraCardItem.rankKey(engraveRank()))),
                uiKey + "rank.tooltip", this::cycleEngraveRank));
        return MachineUi.multiblockPage(this, controls);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        String uiKey = "hypercluster.machine.lora_engraving_chamber.";
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(recipeLogic.isWorkingEnabled(), recipeLogic.isActive())
                .setWorkingStatusKeys("gtceu.multiblock.idling", "gtceu.multiblock.work_paused", uiKey + "working")
                .addCustom(lines -> {
                    if (!isFormed()) {
                        return;
                    }
                    if (recipeLogic.getDuration() > 0) {
                        lines.add(Component.translatable(uiKey + "progress",
                                Component.literal(String.valueOf(recipeLogic.getProgress()))
                                        .withStyle(ChatFormatting.AQUA),
                                Component.literal(String.valueOf(recipeLogic.getDuration()))
                                        .withStyle(ChatFormatting.AQUA))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    if (pendingBackdoor) {
                        lines.add(Component.translatable(uiKey + "backdoor_warning").withStyle(ChatFormatting.RED));
                    }
                })
                .addWorkingStatusLine();
    }
}
