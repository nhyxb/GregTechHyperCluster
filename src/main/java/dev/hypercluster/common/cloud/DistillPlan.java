package dev.hypercluster.common.cloud;

/**
 * 0.6.8 · the closed-source distillation contract (pure, GameTest-assertable).
 *
 * <p>
 * The satellite ground station's <b>distillation mode</b> spends Tokens asking a closed-source
 * model for <b>watermarked synthetic data</b>: one clean dataset in, one watermarked synthetic
 * dataset of the same domain out. Feeding that data to a tensor pretraining run roughly halves
 * the training time — the provider's watermarks, however, stay in the weights unless the data
 * was scrubbed in a data tower first.
 *
 * <p>
 * <b>Risk game.</b> The provider watches for model-extraction patterns:
 *
 * <ul>
 * <li>Every distilled round raises the account's <b>suspicion</b> by {@value #ROUND_SUSPICION};
 * rapid-fire rounds (a consecutive distillation streak) add {@value #STREAK_EXTRA} more per
 * round, capped by {@value #STREAK_CAP}.</li>
 * <li><b>Cover traffic</b>: every ordinary (non-distill) cloud round the account runs lowers
 * suspicion by {@value #COVER_RELIEF} and resets the streak — mixing real usage in genuinely
 * hides the extraction.</li>
 * <li>Suspicion also decays on its own: {@value #DECAY_PER_TICKS} points per
 * {@value #DECAY_TICKS} ticks since the last distilled round.</li>
 * <li>At {@value #SUSPICION_LIMIT} the provider trips a <b>403 account ban</b>
 * ({@value CloudTokenLedger#DISTILL_BAN_TICKS} ticks) on the account.</li>
 * <li>A station that holds several bound credential cards rotates to the next clean card once
 * the active account reaches {@value #SOFT_SUSPICION} (预判轮换) or is already banned.</li>
 * </ul>
 *
 * <p>
 * All thresholds are constants here; the ledger keeps the counters, the station acts on them.
 */
public final class DistillPlan {

    /** Tokens one distilled round costs (before the tier/cache/batch/altitude pipeline). */
    public static final long ROUND_PRICE = 80_000L;

    /** Base working time of one distilled round, in ticks (a heavy extraction ask). */
    public static final int BASE_ROUND_TICKS = 200;

    /** Suspicion added per distilled round. */
    public static final int ROUND_SUSPICION = 2;

    /** Extra suspicion per round of an unbroken distillation streak (rapid-fire extraction). */
    public static final int STREAK_EXTRA = 1;

    /** Highest streak bonus one round may add. */
    public static final int STREAK_CAP = 4;

    /** Suspicion a normal (cover-traffic) cloud round removes; it also resets the streak. */
    public static final int COVER_RELIEF = 3;

    /** Suspicion points that decay per {@link #DECAY_TICKS} quiet ticks. */
    public static final int DECAY_PER_TICKS = 1;

    /** Ticks of no distillation after which one suspicion point decays. */
    public static final long DECAY_TICKS = 9_000L;

    /** Suspicion at which the provider trips the 403 ban. */
    public static final int SUSPICION_LIMIT = 12;

    /** Suspicion at which a multi-credential station pre-emptively rotates to the next card. */
    public static final int SOFT_SUSPICION = 8;

    /** Suspicion the account keeps after serving its 403 ban (not a full reset). */
    public static final int POST_BAN_SUSPICION = 4;

    private DistillPlan() {}

    /**
     * Suspicion after one more distilled round: {@code current + ROUND_SUSPICION} plus the
     * streak bonus for a streak of {@code streak} already-consecutive rounds (0 for a fresh
     * streak, so the first round pays no extra).
     */
    public static int suspicionAfter(int current, int streak) {
        int extra = Math.min(STREAK_CAP, Math.max(0, streak) * STREAK_EXTRA);
        return Math.max(0, current + ROUND_SUSPICION + extra);
    }

    /** Suspicion after one ordinary cover-traffic round: relief, floored at zero. */
    public static int relieved(int current) {
        return Math.max(0, current - COVER_RELIEF);
    }

    /** Suspicion after {@code ticksQuiet} ticks without distillation. */
    public static int decayed(int current, long ticksQuiet) {
        if (ticksQuiet <= 0) {
            return current;
        }
        return Math.max(0, current - (int) (ticksQuiet / DECAY_TICKS) * DECAY_PER_TICKS);
    }

    /** True when {@code suspicion} trips the 403 ban. */
    public static boolean bans(int suspicion) {
        return suspicion >= SUSPICION_LIMIT;
    }

    /** True when {@code suspicion} should make a multi-credential station rotate first. */
    public static boolean shouldRotate(int suspicion) {
        return suspicion >= SOFT_SUSPICION;
    }
}
