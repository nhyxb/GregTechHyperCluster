package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockDisplayText;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.cloud.JailbreakPlan;
import dev.hypercluster.common.item.CredentialCardItem;
import dev.hypercluster.common.item.HyperClusterItems;
import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.machine.logic.RedTeamRecipeLogic;
import dev.hypercluster.common.sound.MachineAlerts;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

/** Emits sparks around the isolated test pedestal. */
public class RedTeamSandboxMachine extends WorkableElectricMultiblockMachine
                                   implements com.gregtechceu.gtceu.api.machine.feature.IMachineLife {

    protected static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
            RedTeamSandboxMachine.class, WorkableElectricMultiblockMachine.MANAGED_FIELD_HOLDER);

    private static final DustParticleOptions ADVERSARIAL_SPARK = new DustParticleOptions(
            new Vector3f(0.85f, 0.12f, 0.35f), 1.0f);

    /** Recipe id paths of the two jailbreak-mining rounds (the {@code _card} one uses a patch card). */
    public static final String JAILBREAK = "jailbreak_mining";
    public static final String JAILBREAK_CARD = "jailbreak_mining_card";
    /** Recipe id path prefix of the LoRA backdoor patches. */
    public static final String PATCH_PREFIX = "patch_";
    /** Recipe id path prefix of the certification audits ({@code certify_module_c/b/a}). */
    public static final String CERTIFY_PREFIX = "certify_module_";

    /** 0.6.6 — why the last red-team round was refused (UI only, {@code ""} when all is well). */
    @Persisted
    @DescSynced
    protected String redTeamStatus = "";
    /** 0.6.6 — the card a patch batch consumes ({@link LoraCardItem#encode}). */
    @Persisted
    protected String pendingPatch = "";
    /** 0.6.6 — the ledger order of the jailbreak round in progress ({@code ""} when none). */
    @Persisted
    protected String jailbreakOrder = "";
    /** 0.6.6 — the account whose Tokens the running jailbreak round holds. */
    @Persisted
    protected String jailbreakOwner = "";
    /** 0.6.6 — whether the running jailbreak round runs with a jailbreak patch card. */
    @Persisted
    protected boolean jailbreakWithCard = false;

    /** 0.6.6 — stamp of the last terminal_alert cue (a tripped ban), throttled by {@link MachineAlerts}. */
    protected long lastAlertTick = MachineAlerts.NEVER;

    public RedTeamSandboxMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new RedTeamRecipeLogic(this);
    }

    public String getRedTeamStatus() {
        return redTeamStatus;
    }

    /** The ledger order of the jailbreak round in progress, or {@code ""}. */
    public String getJailbreakOrder() {
        return jailbreakOrder;
    }

    /** The contract of the card a patch batch consumes ({@link LoraCardItem#encode}), or {@code ""}. */
    public String pendingPatch() {
        return pendingPatch;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 · Batch contracts, settled around vanilla //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Opens what the batch about to start needs, before any input is consumed: a jailbreak round
     * holds its Tokens (and is refused while the account is banned or broke), a patch remembers
     * the card it will clean. Returning false keeps the recipe from starting.
     */
    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (isOurs(recipe)) {
            String name = RecipeIds.name(recipe.id);
            if (isJailbreak(name)) {
                if (!openJailbreakRound(name)) {
                    return false;
                }
            } else if (name.startsWith(PATCH_PREFIX)) {
                ItemStack card = importedCardOf(outputItem(recipe));
                if (card.isEmpty()) {
                    return false;
                }
                this.pendingPatch = LoraCardItem.encode(card);
            }
        }
        return super.beforeWorking(recipe);
    }

    /** True for the sandbox's own recipes by id path. */
    public static boolean isJailbreak(String path) {
        return JAILBREAK.equals(path) || JAILBREAK_CARD.equals(path);
    }

    private static boolean isOurs(@Nullable GTRecipe recipe) {
        return recipe != null && recipe.id != null && HyperCluster.MOD_ID.equals(recipe.id.getNamespace());
    }

    /** The open-weight module kept in the import bus as the template of a certification copy. */
    public ItemStack findWeightTemplate() {
        for (ItemStack stack : MultiblockItemBuses.imports(this)) {
            if (stack.getItem() instanceof OpenWeightModuleItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** The first imported stack of {@code item}, or {@code EMPTY}. */
    protected ItemStack importedCardOf(Item item) {
        for (ItemStack stack : MultiblockItemBuses.imports(this)) {
            if (stack.is(item)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** The item of a recipe's first item output (contents are ingredients after a JSON round-trip). */
    private static Item outputItem(GTRecipe recipe) {
        var contents = recipe.getOutputContents(ItemRecipeCapability.CAP);
        if (contents.isEmpty()) {
            return net.minecraft.world.item.Items.AIR;
        }
        ItemStack stack = dev.hypercluster.common.machine.logic.ScrubbingRecipeLogic.outputStack(contents.get(0));
        return stack.isEmpty() ? net.minecraft.world.item.Items.AIR : stack.getItem();
    }

    /** The account bound to the API credential card in the import bus, or {@code null}. */
    @Nullable
    public UUID credentialOwner() {
        for (ItemStack stack : MultiblockItemBuses.imports(this)) {
            if (stack.is(HyperClusterItems.API_CREDENTIAL_CARD.get())) {
                return CredentialCardItem.owner(stack);
            }
        }
        return null;
    }

    /** Holds the round's Tokens; refuses a banned or broke account without charging anything. */
    protected boolean openJailbreakRound(String name) {
        if (!(getLevel() instanceof ServerLevel level)) {
            return false;
        }
        UUID owner = credentialOwner();
        if (owner == null) {
            this.redTeamStatus = "no_credential";
            return false;
        }
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(level);
        if (ledger.isBanned(owner)) {
            this.redTeamStatus = "banned";
            return false;
        }
        boolean card = JAILBREAK_CARD.equals(name);
        String orderId = UUID.randomUUID().toString();
        if (ledger.hold(owner, orderId, JailbreakPlan.price(card)) != CloudTokenLedger.HoldResult.GRANTED) {
            this.redTeamStatus = "no_funds";
            return false;
        }
        this.jailbreakOrder = orderId;
        this.jailbreakOwner = owner.toString();
        this.jailbreakWithCard = card;
        this.redTeamStatus = "";
        return true;
    }

    /** Writes the finished batch's contract: patch, certification copy, or jailbreak settlement. */
    public void settleRedTeamBatch(@Nullable GTRecipe finished, String patch, ItemStack template) {
        if (!isOurs(finished)) {
            return;
        }
        String name = RecipeIds.name(finished.id);
        if (isJailbreak(name)) {
            settleJailbreakRound();
        } else if (name.startsWith(PATCH_PREFIX)) {
            ItemStack clean = LoraCardItem.decode(patch);
            if (!clean.isEmpty()) {
                MultiblockItemBuses.swapFreshExport(this, clean.getItem(), LoraCardItem.patched(clean));
            }
        } else if (name.startsWith(CERTIFY_PREFIX) && !template.isEmpty()) {
            int level = switch (name) {
                case CERTIFY_PREFIX + "a" -> OpenWeightModuleItem.CERT_A;
                case CERTIFY_PREFIX + "b" -> OpenWeightModuleItem.CERT_B;
                default -> OpenWeightModuleItem.CERT_C;
            };
            MultiblockItemBuses.swapFreshExport(this, template.getItem(),
                    OpenWeightModuleItem.certify(template, level));
        }
    }

    /** A jailbreak round finished: its hold becomes final spend and the provider's dice are rolled. */
    protected void settleJailbreakRound() {
        if (jailbreakOrder.isEmpty() || !(getLevel() instanceof ServerLevel level)) {
            return;
        }
        CloudTokenLedger ledger = CloudTokenLedger.getOrCreate(level);
        ledger.settle(jailbreakOrder);
        boolean tripped = JailbreakPlan.rollsBan(jailbreakWithCard,
                level.random.nextInt(Math.max(1, JailbreakPlan.banOneIn(jailbreakWithCard))));
        if (tripped) {
            try {
                ledger.banFor(UUID.fromString(jailbreakOwner), JailbreakPlan.BAN_TICKS);
            } catch (IllegalArgumentException ignored) {
                // A malformed owner id in the save: nothing to ban, the round still settles.
            }
            this.redTeamStatus = "tripped";
            this.lastAlertTick = MachineAlerts.play(getLevel(), getPos(), lastAlertTick, getOffsetTimer());
        }
        this.jailbreakOrder = "";
        this.jailbreakOwner = "";
    }

    /** A round that never finishes (interrupted, structure torn down) gets its hold refunded once. */
    public void abandonRedTeamBatch() {
        if (!jailbreakOrder.isEmpty() && getLevel() instanceof ServerLevel level) {
            CloudTokenLedger.getOrCreate(level).release(jailbreakOrder);
        }
        this.jailbreakOrder = "";
        this.jailbreakOwner = "";
    }

    @Override
    public void onStructureInvalid() {
        abandonRedTeamBatch();
        super.onStructureInvalid();
    }

    @Override
    public void onUnload() {
        abandonRedTeamBatch();
        super.onUnload();
    }

    @Override
    public void onMachineRemoved() {
        abandonRedTeamBatch();
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Ambience //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void animateTick(RandomSource random) {
        super.animateTick(random);
        if (getRenderState().getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != RecipeLogic.Status.WORKING) {
            return;
        }
        // Structure-relative: the controller sits at local (3,0,0) — the front-wall console of
        // the floor — and the isolated sturdy pedestal column stands at local (3, 1..2, 3),
        // three blocks behind it in the hollow interior.
        Direction back = getFrontFacing().getOpposite();
        BlockPos pedestal = getPos().above(1 + random.nextInt(2)).relative(back, 3);
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double x = pedestal.getX() + 0.5 + Math.cos(angle);
            double y = pedestal.getY() + 0.2 + random.nextDouble() * 0.8;
            double z = pedestal.getZ() + 0.5 + Math.sin(angle);
            if (random.nextBoolean()) {
                getLevel().addParticle(ParticleTypes.PORTAL, x, y, z,
                        (random.nextDouble() - 0.5) * 0.04, -0.02 - random.nextDouble() * 0.04,
                        (random.nextDouble() - 0.5) * 0.04);
            } else {
                getLevel().addParticle(ADVERSARIAL_SPARK, x, y, z,
                        (random.nextDouble() - 0.5) * 0.03, 0.04 + random.nextDouble() * 0.05,
                        (random.nextDouble() - 0.5) * 0.03);
            }
        }
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // UI //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void addDisplayText(List<Component> textList) {
        String uiKey = "hypercluster.machine.red_team_sandbox.";
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(recipeLogic.isWorkingEnabled(), recipeLogic.isActive())
                .setWorkingStatusKeys("gtceu.multiblock.idling", "gtceu.multiblock.work_paused", uiKey + "working")
                .addCustom(lines -> {
                    if (isFormed() && !redTeamStatus.isEmpty()) {
                        lines.add(Component.translatable(uiKey + "status." + redTeamStatus,
                                Component
                                        .literal(
                                                String.format(java.util.Locale.ROOT, "%,d", JailbreakPlan.price(false)))
                                        .withStyle(ChatFormatting.GOLD))
                                .withStyle("tripped".equals(redTeamStatus) ? ChatFormatting.RED : ChatFormatting.GRAY));
                    }
                })
                .addWorkingStatusLine();
    }
}
