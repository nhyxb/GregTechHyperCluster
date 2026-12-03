package dev.hypercluster.common.machine.training;

import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.data.TelemetryDomain;
import dev.hypercluster.common.item.OpenWeightModuleItem;

/**
 * 0.6.8 · the domain-mix anti-overfitting contract (pure, GameTest-assertable).
 *
 * <p>
 * A tensor pretraining cluster records the domain of every dataset it has fed in a sliding
 * window of its last {@value #WINDOW} completed runs. The window is packed into one {@code long}
 * — three bits per run ({@value #BITS_PER_ENTRY}), newest entry at the low end, oldest shifted
 * out first — so it rides the machine's persisted NBT without array plumbing.
 *
 * <p>
 * The distribution decides the exported module's weight quality:
 *
 * <ul>
 * <li><b>Overfitting penalty.</b> Feeding the same domain {@value #OVERFIT_STREAK} or more times
 * in a row stamps {@value OpenWeightModuleItem#OVERFIT_TAG} on the exported module (levels
 * 1–{@value #MAX_OVERFIT}); a deployed overfit model serves a visibly weaker by-product bonus.
 * A deeper streak does not deepen the penalty past level {@value #MAX_OVERFIT} — the damage
 * stops growing, it never heals by itself either.</li>
 * <li><b>Balanced bonus.</b> A window that has seen every one of the four telemetry domains
 * clears the penalty and stamps {@value OpenWeightModuleItem#BALANCED_TAG}: the deployed model
 * serves an extra by-product bonus (均衡加成).</li>
 * </ul>
 *
 * <p>
 * Everything here is a pure function of the packed window plus the next domain, so GameTests
 * can assert the whole contract without a world.
 */
public final class DomainMix {

    /** Completed runs the cluster remembers (the sliding window). */
    public static final int WINDOW = 8;

    /** Bits one domain slot occupies inside the packed window (3 bits: 4 domains + virgin). */
    public static final int BITS_PER_ENTRY = 3;

    /** Consecutive same-domain runs (inclusive) that start stamping the overfit penalty. */
    public static final int OVERFIT_STREAK = 3;

    /** Highest overfit level the penalty ever stamps. */
    public static final int MAX_OVERFIT = 2;

    /** Distinct domains (of the four) a window must cover to count as balanced. */
    public static final int BALANCED_DISTINCT = 4;

    /** The sentinel a never-written slot reads. */
    public static final int VIRGIN = 0b111;

    /** The all-virgin window of a fresh cluster. */
    public static final long EMPTY = virginWindow();

    /** Bit mask of one entry. */
    private static final int ENTRY_MASK = 0b111;

    private DomainMix() {}

    /** The fresh window: every slot virgin. */
    private static long virginWindow() {
        long window = 0L;
        for (int i = 0; i < WINDOW; i++) {
            window = window << BITS_PER_ENTRY | VIRGIN;
        }
        return window;
    }

    /** Packs {@code domain} into slot 0 of the window, dropping the oldest entry. */
    public static long push(long window, TelemetryDomain domain) {
        int index = domain == null ? VIRGIN : domain.ordinal();
        long entries = window << BITS_PER_ENTRY | (index & ENTRY_MASK);
        long capacity = (long) WINDOW * BITS_PER_ENTRY;
        return entries & ((1L << capacity) - 1);
    }

    /** The raw id stored in slot {@code slot} (0 = newest, {@value #WINDOW}-1 = oldest). */
    public static int entryAt(long window, int slot) {
        slot = Math.max(0, Math.min(WINDOW - 1, slot));
        return (int) (window >>> (slot * BITS_PER_ENTRY)) & ENTRY_MASK;
    }

    /** True when slot {@code slot} of the window was never written by a completed run. */
    public static boolean isVirginSlot(long window, int slot) {
        return entryAt(window, slot) == VIRGIN;
    }

    /** How many of the four telemetry domains the window has seen at least once. */
    public static int distinctDomains(long window) {
        boolean[] seen = new boolean[TelemetryDomain.values().length];
        for (int slot = 0; slot < WINDOW; slot++) {
            int entry = entryAt(window, slot);
            if (entry < seen.length) {
                seen[entry] = true;
            }
        }
        int distinct = 0;
        for (boolean s : seen) {
            if (s) {
                distinct++;
            }
        }
        return distinct;
    }

    /** True when the window covers every telemetry domain (the 均衡加成 condition). */
    public static boolean isBalanced(long window) {
        return distinctDomains(window) >= BALANCED_DISTINCT;
    }

    /** Length of the run of identical real (non-virgin) entries at the head of the window. */
    public static int headStreak(long window) {
        if (isVirginSlot(window, 0)) {
            return 0;
        }
        int newest = entryAt(window, 0);
        int streak = 1;
        while (streak < WINDOW && entryAt(window, streak) == newest) {
            streak++;
        }
        return streak;
    }

    /**
     * The overfit level the window stamps: 0 below the streak threshold, then
     * {@code 1 + (streak - OVERFIT_STREAK)} capped at {@value #MAX_OVERFIT}.
     */
    public static int overfitLevel(long window) {
        int streak = headStreak(window);
        if (streak < OVERFIT_STREAK) {
            return 0;
        }
        return Math.min(MAX_OVERFIT, 1 + (streak - OVERFIT_STREAK));
    }

    /**
     * One completed run's weight-quality verdict: balanced wins over everything (均衡混喂消除惩罚
     * 并获得均衡加成), otherwise the head-streak overfit level applies.
     *
     * @param balanced stamped on the module when the mixed window qualifies
     * @param overfit  the overfit level to stamp ({@code 0} = none)
     */
    public record Verdict(boolean balanced, int overfit) {

        /** Writes the verdict onto a fresh copy of the exported module. */
        public ItemStack applyTo(ItemStack module) {
            ItemStack stamped = OpenWeightModuleItem.markBalanced(module, balanced());
            return OpenWeightModuleItem.markOverfit(stamped, overfit());
        }
    }

    /** The verdict for a module whose run just pushed {@code domain} into {@code window}. */
    public static Verdict verdictAfter(long window, TelemetryDomain domain) {
        long updated = push(window, domain);
        if (isBalanced(updated)) {
            return new Verdict(true, 0);
        }
        return new Verdict(false, overfitLevel(updated));
    }
}
