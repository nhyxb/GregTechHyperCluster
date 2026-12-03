package dev.hypercluster.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import dev.hypercluster.common.data.TelemetryDomain;

import java.util.List;

import javax.annotation.Nullable;

/**
 * 0.6.8 · a synthetic dataset distilled from a closed-source model.
 *
 * <p>
 * Two registry items share this class: the {@code watermarked_synthetic_dataset} (straight from
 * a satellite station's distillation round) and the {@code distilled_synthetic_dataset} (the
 * same data after a data tower has scrubbed the provider's watermarks off). Both carry the
 * training domain in {@value #DOMAIN_TAG}; neither is a real high-purity domain dataset — the
 * tensor pretraining cluster reads the tag and accepts them as feedstock, at double speed.
 *
 * <p>
 * The watermark is the on-disk contract the risk game revolves around: feeding a
 * <b>watermarked</b> stack stamps {@value OpenWeightModuleItem#WATERMARK_TAG} on the exported
 * module (weaker deployed bonus, red alert line on the router); the scrubbed variant trains
 * clean at the same speed with no flag at all.
 */
public class SyntheticDatasetItem extends TooltipItem {

    /** The training domain the synthetic data was distilled for ({@code mining}, ...). */
    public static final String DOMAIN_TAG = "hc_domain";

    /** True when {@code stack} is a watermarked synthetic dataset. */
    public static boolean isWatermarked(ItemStack stack) {
        return stack.getItem() instanceof SyntheticDatasetItem && isWatermarkedItem(stack.getItem());
    }

    /** Registry-identity check that does not need a stack. */
    public static boolean isWatermarkedItem(Item item) {
        return item == HyperClusterItems.WATERMARKED_SYNTHETIC_DATASET.get();
    }

    /** True when {@code stack} is a scrubbed (clean) synthetic dataset. */
    public static boolean isDistilled(ItemStack stack) {
        return stack.getItem() instanceof SyntheticDatasetItem &&
                stack.getItem() == HyperClusterItems.DISTILLED_SYNTHETIC_DATASET.get();
    }

    /** True when {@code stack} is either synthetic variant (pretraining feedstock). */
    public static boolean isSynthetic(ItemStack stack) {
        return stack.getItem() instanceof SyntheticDatasetItem;
    }

    /** The training domain tagged on {@code stack}, or {@code null}. */
    @Nullable
    public static TelemetryDomain domain(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        String id = tag == null ? "" : tag.getString(DOMAIN_TAG);
        return TelemetryDomain.byId(id);
    }

    /** A watermarked copy of {@code stack} for the given domain (one item). */
    public static ItemStack watermarked(TelemetryDomain domain) {
        return withDomain(new ItemStack(HyperClusterItems.WATERMARKED_SYNTHETIC_DATASET.get()), domain);
    }

    /** A scrubbed copy for the given domain (one item). */
    public static ItemStack distilled(TelemetryDomain domain) {
        return withDomain(new ItemStack(HyperClusterItems.DISTILLED_SYNTHETIC_DATASET.get()), domain);
    }

    /** Copies the domain tag from {@code source} onto {@code target}. */
    public static ItemStack copyDomain(ItemStack source, ItemStack target) {
        CompoundTag tag = source.getTag();
        if (tag == null || !tag.contains(DOMAIN_TAG)) {
            return target;
        }
        target.getOrCreateTag().putString(DOMAIN_TAG, tag.getString(DOMAIN_TAG));
        return target;
    }

    private static ItemStack withDomain(ItemStack stack, TelemetryDomain domain) {
        if (domain != null) {
            stack.getOrCreateTag().putString(DOMAIN_TAG, domain.id());
        }
        return stack;
    }

    public SyntheticDatasetItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        TelemetryDomain domain = domain(stack);
        if (domain != null) {
            tooltip.add(Component.translatable("item.hypercluster.synthetic_dataset.domain",
                    Component.translatable(domain.displayKey())).withStyle(ChatFormatting.AQUA));
        }
        if (isWatermarked(stack)) {
            tooltip.add(Component.translatable("item.hypercluster.synthetic_dataset.watermarked")
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(Component.translatable("item.hypercluster.synthetic_dataset.distilled")
                    .withStyle(ChatFormatting.GREEN));
        }
    }
}
