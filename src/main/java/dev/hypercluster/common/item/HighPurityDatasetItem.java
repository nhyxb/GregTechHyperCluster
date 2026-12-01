package dev.hypercluster.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

import javax.annotation.Nullable;

/**
 * 0.6.6 · a high-purity domain dataset ({@code hypercluster:high_purity_<domain>_dataset}).
 *
 * <p>
 * The scrubbing tower occasionally mixes a <b>poisoned sample</b> into a batch (低概率混入中毒样
 * 本): such a stack carries {@value #POISON_TAG} and is flagged in its tooltip. Engraving a LoRA
 * card from it without a red-team scan first hands the card a controllable backdoor; a red-team
 * pass cleans the dataset. A clean dataset carries no tag and stacks with every other clean one.
 */
public class HighPurityDatasetItem extends TooltipItem {

    /** Non-zero when the batch mixes poisoned samples. */
    public static final String POISON_TAG = "hc_poison";

    public HighPurityDatasetItem(Properties properties) {
        super(properties);
    }

    /** True when the dataset carries poisoned samples. */
    public static boolean isPoisoned(ItemStack stack) {
        return stack.getItem() instanceof HighPurityDatasetItem && stack.hasTag() &&
                stack.getTag().getBoolean(POISON_TAG);
    }

    /** A copy of {@code stack} flagged as poisoned (one item; it no longer stacks with clean sets). */
    public static ItemStack poisoned(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        copy.getOrCreateTag().putBoolean(POISON_TAG, true);
        return copy;
    }

    /** A clean copy of {@code stack}: no tag, so it stacks with every other clean dataset. */
    public static ItemStack cleaned(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (copy.hasTag()) {
            copy.getTag().remove(POISON_TAG);
            if (copy.getTag().isEmpty()) {
                copy.setTag(null);
            }
        }
        return copy;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (isPoisoned(stack)) {
            tooltip.add(Component.translatable("item.hypercluster.dataset.poisoned")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
