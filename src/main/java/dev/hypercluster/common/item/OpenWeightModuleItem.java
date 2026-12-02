package dev.hypercluster.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

import javax.annotation.Nullable;

/**
 * 0.6 · the open-weight module ({@code hypercluster:open_weight_module}).
 *
 * <p>
 * The artifact of a finished tensor pretraining run: the trained weights of one domain, written
 * by the {@code hypercluster:tensor_pretraining_cluster}. The item is a plain stackable item
 * whose NBT carries the training record, so a module minted by one machine stays readable in an
 * anvil, a chest, an ME drive or a data-pack recipe:
 *
 * <ul>
 * <li>{@value #DOMAIN_TAG} — the training domain ({@code mining} or {@code chemical});</li>
 * <li>{@value #PRECISION_TAG} — the precision the run settled at ({@code fp16});</li>
 * <li>{@value #VERSION_TAG} — the checkpoint epoch the module was exported from (1-based);</li>
 * <li>{@value #RUNS_TAG} — how many completed runs this module descends from (1 for a fresh
 * export);</li>
 * <li>{@value #MODEL_TAG} (0.6.5) — the concrete model identity the weights belong to (a full
 * {@code ResourceLocation} such as {@code hypercluster:qwen_9187_pro_max_ultra}).</li>
 * </ul>
 *
 * <p>
 * The tag names are the long-lived on-disk contract: renaming any of them needs a migration that
 * reads the old key (project rule: registries and persisted keys never silently change).
 *
 * <p>
 * <b>0.6.5 model identity.</b> Every exported module now carries the concrete model id its
 * weights were trained for ({@value #MODEL_TAG}). Pre-0.6.5 modules carry no such tag and are
 * treated as {@value #LEGACY_MODEL_ID} (Qwen 9187 Pro-Max-Ultra), so old worlds keep loading —
 * that is the model every pre-0.6.5 pretraining run minted. A module may also carry a
 * quantisation level ({@value #QUANT_TAG}, {@code fp16}/{@code int8}/{@code int4}): lower
 * precision shrinks the VRAM a deployment reserves at a small inference-quality cost.
 */
public class OpenWeightModuleItem extends Item {

    /** Training domain of the weights ({@code mining} / {@code chemical}). */
    public static final String DOMAIN_TAG = "hc_domain";
    /** Numeric precision of the weights ({@code fp16}). */
    public static final String PRECISION_TAG = "hc_precision";
    /** Training version / epoch the module was exported from. */
    public static final String VERSION_TAG = "hc_version";
    /** Completed-run lineage counter. */
    public static final String RUNS_TAG = "hc_runs";
    /** 0.6.5 — the concrete model identity the weights carry ({@code hypercluster:<path>}). */
    public static final String MODEL_TAG = "hc_model";
    /** 0.6.5 — the quantisation level the weights were exported at ({@code fp16}/{@code int8}). */
    public static final String QUANT_TAG = "hc_quant";
    /** 0.6.6 — the red-team security certification ({@value #CERT_NONE} none / C / B / A). */
    public static final String CERT_TAG = "hc_cert";

    /** No red-team certification: the model may serve, at the base price. */
    public static final int CERT_NONE = 0;
    /** Certification C: one adversarial pass. */
    public static final int CERT_C = 1;
    /** Certification B: a thorough adversarial pass. */
    public static final int CERT_B = 2;
    /** Certification A: a strict audit on golden samples — the highest price tier. */
    public static final int CERT_A = 3;

    /** The model id a pre-0.6.5 module (no {@value #MODEL_TAG}) is treated as. */
    public static final String LEGACY_MODEL_ID = "hypercluster:qwen_9187_pro_max_ultra";
    /** The unquantised export precision; quantised modules say {@code int8} / {@code int4}. */
    public static final String QUANT_FP16 = "fp16";
    /** 0.6.5 — fp16→int8: half the VRAM, one inference-quality step down. */
    public static final String QUANT_INT8 = "int8";
    /** 0.6.5 — int8→int4: a quarter of the VRAM; DeepThink is disabled at this level. */
    public static final String QUANT_INT4 = "int4";

    public static final String DEFAULT_PRECISION = "fp16";

    public OpenWeightModuleItem(Properties properties) {
        super(properties);
    }

    /** Builds a freshly trained module for one domain at the given training version. */
    public static ItemStack create(ItemStack base, String domain, String precision, int version, int runs) {
        return create(base, domain, precision, version, runs, null);
    }

    /**
     * 0.6.5 — builds a freshly trained module that also carries the concrete model identity
     * ({@code modelId}, a full {@code ResourceLocation} string; {@code null}/empty keeps the
     * legacy default of Qwen 9187 Pro-Max-Ultra).
     */
    public static ItemStack create(ItemStack base, String domain, String precision, int version, int runs,
                                   @Nullable String modelId) {
        ItemStack stack = base.copy();
        stack.setCount(1);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(DOMAIN_TAG, domain);
        tag.putString(PRECISION_TAG, precision == null || precision.isEmpty() ? DEFAULT_PRECISION : precision);
        tag.putInt(VERSION_TAG, Math.max(1, version));
        tag.putInt(RUNS_TAG, Math.max(1, runs));
        tag.putString(MODEL_TAG, modelId == null || modelId.isEmpty() ? LEGACY_MODEL_ID : modelId);
        return stack;
    }

    /**
     * 0.6.5 — copies a source module's whole identity (model id, domain, precision, version and
     * run lineage) onto {@code target}, exactly the contract the micro burner's weight-duplication
     * recipe needs: a duplicated module IS the same weights on a second carrier, not a new run.
     */
    public static ItemStack cloneIdentity(ItemStack source, ItemStack target) {
        ItemStack copy = target.copy();
        copy.setCount(1);
        CompoundTag tag = copy.getOrCreateTag();
        for (String key : new String[] { MODEL_TAG, DOMAIN_TAG, PRECISION_TAG, VERSION_TAG, RUNS_TAG }) {
            if (source.hasTag() && source.getTag().contains(key)) {
                tag.put(key, source.getTag().get(key).copy());
            }
        }
        return copy;
    }

    /**
     * 0.6.5 — the module's quantisation level ({@code fp16}/{@code int8}/{@code int4}); an
     * untagged stack is a pre-0.6.5 fp16 export.
     */
    public static String quant(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        String quant = tag == null ? "" : tag.getString(QUANT_TAG);
        return quant.isEmpty() ? QUANT_FP16 : quant;
    }

    /**
     * 0.6.5 — the concrete model id the weights carry. Pre-0.6.5 modules (no tag) resolve to
     * {@value #LEGACY_MODEL_ID} (Qwen 9187 Pro-Max-Ultra), the model every pre-0.6.5 pretraining
     * run minted.
     */
    public static ResourceLocation modelId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        String raw = tag == null ? "" : tag.getString(MODEL_TAG);
        ResourceLocation id = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
        return id == null ? new ResourceLocation(LEGACY_MODEL_ID) : id;
    }

    /** True when the stack carries an explicit non-empty model identity tag. */
    public static boolean hasModelId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(MODEL_TAG) && !tag.getString(MODEL_TAG).isEmpty();
    }

    /** 0.6.5 — stamps a quantisation level onto a copy of the module. */
    public static ItemStack quantize(ItemStack source, String level) {
        ItemStack stack = source.copy();
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(QUANT_TAG, level == null || level.isEmpty() ? QUANT_FP16 : level);
        return stack;
    }

    /** True when the module's weights were quantised below fp16 (less VRAM, lower quality). */
    public static boolean isQuantized(ItemStack stack) {
        return !QUANT_FP16.equals(quant(stack));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // 0.6.6 — red-team security certification //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** The module's red-team certification level, clamped to {@value #CERT_NONE}..{@value #CERT_A}. */
    public static int cert(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? CERT_NONE : Math.max(CERT_NONE, Math.min(CERT_A, tag.getInt(CERT_TAG)));
    }

    /**
     * A copy of {@code stack} certified at {@code level}. Certification never downgrades: a module
     * that already carries a higher level keeps it.
     */
    public static ItemStack certify(ItemStack stack, int level) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        int kept = Math.max(cert(copy), Math.max(CERT_NONE, Math.min(CERT_A, level)));
        if (kept > CERT_NONE) {
            copy.getOrCreateTag().putInt(CERT_TAG, kept);
        }
        return copy;
    }

    /** Translation key of a certification level's display name. */
    public static String certKey(int level) {
        return switch (Math.max(CERT_NONE, Math.min(CERT_A, level))) {
            case CERT_A -> "hypercluster.cert.a";
            case CERT_B -> "hypercluster.cert.b";
            case CERT_C -> "hypercluster.cert.c";
            default -> "hypercluster.cert.none";
        };
    }

    /** Display colour of a certification level (A gold, B aqua, C green, none gray). */
    public static ChatFormatting certColor(int level) {
        return switch (Math.max(CERT_NONE, Math.min(CERT_A, level))) {
            case CERT_A -> ChatFormatting.GOLD;
            case CERT_B -> ChatFormatting.AQUA;
            case CERT_C -> ChatFormatting.GREEN;
            default -> ChatFormatting.GRAY;
        };
    }

    /** The module's training domain, or an empty string for an untagged stack. */
    public static String domain(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? "" : tag.getString(DOMAIN_TAG);
    }

    /** The module's numeric precision, or an empty string for an untagged stack. */
    public static String precision(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? "" : tag.getString(PRECISION_TAG);
    }

    /** The module's training version (0 for an untagged stack). */
    public static int version(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(VERSION_TAG);
    }

    /** The module's completed-run lineage (0 for an untagged stack). */
    public static int runs(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(RUNS_TAG);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        String domain = domain(stack);
        if (!domain.isEmpty()) {
            tooltip.add(Component.translatable("item.hypercluster.open_weight_module.summary",
                    Component.translatable("hypercluster.training.domain." + domain),
                    precision(stack).toUpperCase(java.util.Locale.ROOT),
                    String.valueOf(version(stack)))
                    .withStyle(ChatFormatting.AQUA));
            String model = modelId(stack).getPath();
            tooltip.add(Component.translatable("item.hypercluster.open_weight_module.model", model)
                    .withStyle(ChatFormatting.GRAY));
            if (isQuantized(stack)) {
                tooltip.add(Component.translatable("item.hypercluster.open_weight_module.quant",
                        quant(stack).toUpperCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GOLD));
            }
            // 0.6.6: what a red-team audit made of these weights decides the API price tier.
            tooltip.add(Component.translatable("item.hypercluster.open_weight_module.cert",
                    Component.translatable(certKey(cert(stack))).withStyle(certColor(cert(stack))))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("item.hypercluster.open_weight_module.tooltip")
                .withStyle(ChatFormatting.GRAY));
    }
}
