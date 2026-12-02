package dev.hypercluster.common.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.model.AIModelDefinition.Family;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

/**
 * 0.6.6 · a LoRA card ({@code hypercluster:<domain>_lora_card} or {@code merged_lora_card}).
 *
 * <p>
 * Up to 0.6.5 a LoRA card was a plain stackable item: "mining" or "chemical", nothing else.
 * Since 0.6.6 the engraving chamber writes the card's contract into NBT:
 *
 * <ul>
 * <li>{@value #FAMILY_TAG} — the open-weight family the card was engraved for
 * ({@code qwen} / {@code deepseek} / {@code glm}). In a MoE router the card only takes effect on
 * a model of that family (插到其他家族无效). <b>A card without the tag (pre-0.6.6) is Qwen</b>,
 * the same default pre-0.6.6 weights resolve to, so old cards keep working where they did.</li>
 * <li>{@value #RANK_TAG} — the rank (阶数): low / mid / high. A higher rank strengthens the
 * card's by-product bonus and reserves more VRAM.</li>
 * <li>{@value #DOMAINS_TAG} — the domains the card covers. A domain card lists one; a
 * <b>merged</b> card (engraved from two same-family cards of different domains) lists several and
 * takes effect for each of them at a discount, for one slot and less VRAM than two cards.</li>
 * <li>{@value #BACKDOOR_TAG} — the card was engraved from poisoned samples without a red-team
 * scan. The backdoor is controllable: extra power draw, a weaker bonus and a little scrap noise —
 * it never damages the machine. A red-team pass patches it.</li>
 * </ul>
 *
 * <p>
 * The tag names are the on-disk contract; they never change silently.
 */
public class LoraCardItem extends TooltipItem {

    /** The open-weight family the card was engraved for ({@code qwen} / {@code deepseek} / {@code glm}). */
    public static final String FAMILY_TAG = "hc_family";
    /** The rank (阶数) of the card: {@value #RANK_LOW}..{@value #RANK_HIGH}. */
    public static final String RANK_TAG = "hc_rank";
    /** The domain ids the card covers (a string list). */
    public static final String DOMAINS_TAG = "hc_domains";
    /** Non-zero when the card carries the controllable backdoor of a poisoned engraving. */
    public static final String BACKDOOR_TAG = "hc_backdoor";

    public static final int RANK_LOW = 1;
    public static final int RANK_MID = 2;
    public static final int RANK_HIGH = 3;

    /** VRAM of one card as a percentage of the model's per-card base, by rank. */
    private static final int[] RANK_VRAM_PERCENT = { 0, 100, 150, 200 };
    /** By-product bonus above 100%, by rank, for a single-domain card (×2 / ×3 / ×4). */
    private static final int[] RANK_BONUS_PERCENT = { 0, 100, 200, 300 };
    /** A merged card keeps this fraction of the rank bonus and costs this fraction of two cards. */
    public static final double MERGED_FACTOR = 0.75;

    private static final String[] RANK_KEYS = { "", "hypercluster.lora.rank.low", "hypercluster.lora.rank.mid",
            "hypercluster.lora.rank.high" };

    /** The card's own domain, or {@code null} for the merged card item. */
    @Nullable
    private final TelemetryDomain domain;

    public LoraCardItem(Properties properties, @Nullable TelemetryDomain domain) {
        super(properties);
        this.domain = domain;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Reading the contract //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** The family the card was engraved for; an untagged (pre-0.6.6) card is Qwen. */
    public static Family family(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return Family.byId(tag == null ? null : tag.getString(FAMILY_TAG));
    }

    /** True when a card of {@code family} takes effect on a model of {@code modelFamily}. */
    public static boolean matchesFamily(ItemStack card, Family modelFamily) {
        return card.getItem() instanceof LoraCardItem && family(card) == modelFamily;
    }

    /** The rank (阶数) of the card, clamped to {@value #RANK_LOW}..{@value #RANK_HIGH}. */
    public static int rank(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? RANK_LOW : Math.max(RANK_LOW, Math.min(RANK_HIGH, tag.getInt(RANK_TAG)));
    }

    public static String rankKey(int rank) {
        return RANK_KEYS[Math.max(RANK_LOW, Math.min(RANK_HIGH, rank))];
    }

    /** The domain ids the card covers, in engraved order (never empty for a real card). */
    public static List<String> domains(ItemStack stack) {
        List<String> domains = new ArrayList<>();
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(DOMAINS_TAG, Tag.TAG_LIST)) {
            ListTag list = tag.getList(DOMAINS_TAG, Tag.TAG_STRING);
            for (int index = 0; index < list.size(); index++) {
                String id = list.getString(index);
                if (TelemetryDomain.byId(id) != null && !domains.contains(id)) {
                    domains.add(id);
                }
            }
        }
        if (domains.isEmpty() && stack.getItem() instanceof LoraCardItem card && card.domain != null) {
            domains.add(card.domain.id()); // pre-0.6.6 card: the item itself names its domain
        }
        return domains;
    }

    /** True when the card takes effect for recipes of {@code domain}. */
    public static boolean covers(ItemStack stack, String domain) {
        return domains(stack).contains(domain);
    }

    /** True for a merged card (engraved from two cards, covering several domains). */
    public static boolean isMerged(ItemStack stack) {
        return domains(stack).size() > 1;
    }

    /** True when the card still carries the backdoor of a poisoned engraving. */
    public static boolean hasBackdoor(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(BACKDOOR_TAG);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Pure pricing (GameTest-assertable) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * VRAM one card reserves on a model whose plain LoRA costs {@code basePerCard} TB: the base
     * scaled by the rank, times the number of domains, times {@link #MERGED_FACTOR} for a merged
     * card. Two merged rank-I cards on a 4 TB model cost 6 TB instead of 8.
     */
    public static int vramTerabytes(ItemStack card, int basePerCard) {
        if (basePerCard <= 0) {
            return 0;
        }
        if (!(card.getItem() instanceof LoraCardItem)) {
            return basePerCard; // a plain slot count: one unranked card
        }
        int domains = Math.max(1, domains(card).size());
        double terabytes = basePerCard * RANK_VRAM_PERCENT[rank(card)] / 100.0 * domains;
        if (domains > 1) {
            terabytes *= MERGED_FACTOR;
        }
        return Math.max(1, (int) Math.round(terabytes));
    }

    /**
     * The by-product chance multiplier in percent ({@code 200} = ×2): ×2 / ×3 / ×4 by rank for a
     * single-domain card, {@link #MERGED_FACTOR} of that for a merged card (两边生效但加成打折),
     * and a backdoored card only keeps half of its bonus (降效).
     */
    public static int chancePercent(ItemStack card) {
        if (!(card.getItem() instanceof LoraCardItem)) {
            return RANK_BONUS_PERCENT[RANK_LOW] + 100;
        }
        int bonus = RANK_BONUS_PERCENT[rank(card)];
        if (isMerged(card)) {
            bonus = (int) Math.round(bonus * MERGED_FACTOR);
        }
        if (hasBackdoor(card)) {
            bonus = (bonus + 1) / 2;
        }
        return 100 + bonus;
    }

    /**
     * The same bonus relative to a rank-I single-domain card, in percent: what scales a circuit #3
     * recipe's listed by-product chance (rank I 100%, rank II 150%, rank III 200%; a merged or
     * backdoored card below 100%). A non-card slot counts as the rank-I figure.
     */
    public static int relativeChancePercent(ItemStack card) {
        return (int) Math.round(chancePercent(card) * 100.0 / (RANK_BONUS_PERCENT[RANK_LOW] + 100));
    }

    /** EU/t a resident backdoored card draws on top of the model's own bill (额外耗电). */
    public static long backdoorEUt(ItemStack card) {
        return hasBackdoor(card) ? BACKDOOR_EU_T : 0L;
    }

    /** Extra EU/t per backdoored LoRA card while the model is resident. */
    public static final long BACKDOOR_EU_T = 2048L;

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Writing the contract //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** A copy of {@code base} carrying the full contract (family, rank, covered domains, backdoor). */
    public static ItemStack stamp(ItemStack base, Family family, int rank, List<String> domains,
                                  boolean backdoor) {
        ItemStack stack = base.copy();
        stack.setCount(1);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(FAMILY_TAG, family.id());
        tag.putInt(RANK_TAG, Math.max(RANK_LOW, Math.min(RANK_HIGH, rank)));
        ListTag list = new ListTag();
        for (String domain : domains) {
            list.add(StringTag.valueOf(domain));
        }
        tag.put(DOMAINS_TAG, list);
        if (backdoor) {
            tag.putBoolean(BACKDOOR_TAG, true);
        } else {
            tag.remove(BACKDOOR_TAG);
        }
        return stack;
    }

    /** A copy of {@code card} with the backdoor removed (the red-team patch). */
    public static ItemStack patched(ItemStack card) {
        ItemStack stack = card.copy();
        stack.setCount(1);
        if (stack.hasTag()) {
            stack.getTag().remove(BACKDOOR_TAG);
        }
        return stack;
    }

    /**
     * A card's whole stack as the plain string
     * {@code <item id>|family|rank|domain,domain|backdoor}. A machine keeps it in a persisted
     * {@code String} field so a batch interrupted by a save/reload still stamps its output when
     * it finishes (strings are the one persisted type every LDLib field holder accepts).
     */
    public static String encode(ItemStack card) {
        if (!(card.getItem() instanceof LoraCardItem)) {
            return "";
        }
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(card.getItem());
        return item + "|" + family(card).id() + "|" + rank(card) + "|" + String.join(",", domains(card)) +
                "|" + (hasBackdoor(card) ? 1 : 0);
    }

    /** The card {@link #encode} described, or {@link ItemStack#EMPTY} for an empty / unusable spec. */
    public static ItemStack decode(@Nullable String spec) {
        String[] parts = spec == null ? new String[0] : spec.split("\\|", -1);
        if (parts.length != 5) {
            return ItemStack.EMPTY;
        }
        ResourceLocation itemId = ResourceLocation.tryParse(parts[0]);
        Family family = Family.exact(parts[1]);
        int rank;
        try {
            rank = Integer.parseInt(parts[2]);
        } catch (NumberFormatException ignored) {
            return ItemStack.EMPTY;
        }
        if (itemId == null || family == null || rank < RANK_LOW || rank > RANK_HIGH) {
            return ItemStack.EMPTY;
        }
        List<String> domains = new ArrayList<>();
        for (String id : parts[3].split(",", -1)) {
            if (TelemetryDomain.byId(id) != null && !domains.contains(id)) {
                domains.add(id);
            }
        }
        Item item = BuiltInRegistries.ITEM.get(itemId);
        return domains.isEmpty() || !(item instanceof LoraCardItem) ? ItemStack.EMPTY :
                stamp(new ItemStack(item), family, rank, domains, "1".equals(parts[4]));
    }

    private static Item mergedCardItem() {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(HyperCluster.MOD_ID, "merged_lora_card"));
    }

    /**
     * The pure merge rule of {@code merge_lora_cards}: two single-domain cards of the <b>same
     * family and the same rank</b> covering <b>different domains</b> fuse into one merged card
     * that covers both (两边生效但加成打折, for one slot and less VRAM than two cards). A
     * backdoor on either side survives the merge. {@link ItemStack#EMPTY} when the pair does not
     * qualify.
     */
    public static ItemStack merge(ItemStack first, ItemStack second) {
        if (!(first.getItem() instanceof LoraCardItem) || !(second.getItem() instanceof LoraCardItem) ||
                isMerged(first) || isMerged(second) ||
                family(first) != family(second) || rank(first) != rank(second)) {
            return ItemStack.EMPTY;
        }
        List<String> domains = new ArrayList<>(domains(first));
        for (String domain : domains(second)) {
            if (!domains.contains(domain)) {
                domains.add(domain);
            }
        }
        if (domains.size() < 2) {
            return ItemStack.EMPTY; // the same domain twice: nothing to fuse
        }
        return stamp(new ItemStack(mergedCardItem()), family(first), rank(first), domains,
                hasBackdoor(first) || hasBackdoor(second));
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Tooltip //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    @Override
    public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (!(stack.getItem() instanceof LoraCardItem)) {
            return;
        }
        tooltip.add(Component.translatable("item.hypercluster.lora_card.family",
                Component.translatable(family(stack).displayKey()).withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.hypercluster.lora_card.rank",
                Component.translatable(rankKey(rank(stack))).withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.hypercluster.lora_card.domains",
                domains(stack).stream()
                        .map(id -> Component.translatable(TelemetryDomain.byId(id).displayKey())
                                .withStyle(ChatFormatting.AQUA))
                        .collect(Collectors.toCollection(ArrayList::new)))
                .withStyle(ChatFormatting.GRAY));
        if (isMerged(stack)) {
            tooltip.add(Component.translatable("item.hypercluster.lora_card.merged")
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (hasBackdoor(stack)) {
            tooltip.add(Component.translatable("item.hypercluster.lora_card.backdoor")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
