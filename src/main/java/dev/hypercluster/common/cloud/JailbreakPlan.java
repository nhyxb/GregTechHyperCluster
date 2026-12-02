package dev.hypercluster.common.cloud;

/**
 * 0.6.6 · the red-team jailbreak-mining contract (pure, GameTest-assertable).
 *
 * <p>
 * The red-team sandbox can run adversarial mining against the closed-source cloud models. Every
 * round burns adversarial samples (corrupted noise), dials the provider through the operator's
 * API credential and is paid in Tokens up front; it digs out a closed-source clue, sometimes a
 * rare jailbreak fragment — and the provider notices. A round that trips the detector gets the
 * account a <b>429 ban cooldown</b>: every satellite station of that account is refused new
 * rounds until the cooldown expires (local fallback gateways still take over).
 *
 * <p>
 * A jailbreak patch card in the bus selects the sharper variant: better finds, a dearer round
 * and a shorter fuse.
 */
public final class JailbreakPlan {

    /** Tokens one plain jailbreak-mining round costs. */
    public static final long ROUND_PRICE = 40_000L;

    /** Tokens one round with a jailbreak patch card costs (it reaches the priciest model). */
    public static final long CARD_ROUND_PRICE = 60_000L;

    /** One plain round in this many trips the 429 ban. */
    public static final int BAN_ONE_IN = 6;

    /** One patched round in this many trips the 429 ban. */
    public static final int CARD_BAN_ONE_IN = 4;

    /** Ticks a tripped account stays banned (5 minutes). */
    public static final int BAN_TICKS = 6000;

    /** Chance denominators of the two finds, plain / with a jailbreak patch card. */
    public static final int CLUE_ONE_IN = 3;
    public static final int CARD_CLUE_ONE_IN = 2;
    public static final int FRAGMENT_ONE_IN = 16;
    public static final int CARD_FRAGMENT_ONE_IN = 6;

    /** GameTest override of the ban denominator; {@code -1} restores the contract values. */
    private static volatile int banOneInForTest = -1;

    private JailbreakPlan() {}

    /** The Token price of one round. */
    public static long price(boolean jailbreakCard) {
        return jailbreakCard ? CARD_ROUND_PRICE : ROUND_PRICE;
    }

    /** One round in this many trips the ban. */
    public static int banOneIn(boolean jailbreakCard) {
        return banOneInForTest >= 0 ? banOneInForTest : jailbreakCard ? CARD_BAN_ONE_IN : BAN_ONE_IN;
    }

    /** Pins the ban denominator for GameTests ({@code 1} = every round trips, {@code 0} = none). */
    public static void setBanOneInForTest(int oneIn) {
        banOneInForTest = oneIn;
    }

    /**
     * True when a roll of {@code roll} (uniform in {@code 0 .. banOneIn - 1}) trips the ban. A
     * pinned denominator of 0 never trips.
     */
    public static boolean rollsBan(boolean jailbreakCard, int roll) {
        int oneIn = banOneIn(jailbreakCard);
        return oneIn > 0 && roll == 0;
    }

    /** The ban cooldown in seconds. */
    public static int banSeconds() {
        return BAN_TICKS / 20;
    }
}
