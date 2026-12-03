package dev.hypercluster.common.machine.datacenter;

import javax.annotation.Nullable;

/**
 * 0.6.8 · the KV Cache hot-fluid contract (pure, GameTest-assertable).
 *
 * <p>
 * A resident MoE router serving long-context inference exhales <b>KV Cache thermal fluid</b>
 * through an optional fluid export hatch: the attention cache has to go somewhere, and it comes
 * out hot. The nameplate:
 *
 * <ul>
 * <li>{@value #BASE_MB_PER_TICK} mB/t of hot KV fluid while a model is resident, doubled while
 * DeepThink is charged (its long-context passes keep far more attention state per token).</li>
 * <li>Without an export hatch the production simply vents ({@code 排空}) — old structures built
 * before 0.6.8 keep working untouched, and a full hatch throttles nothing either: the router
 * holds the fluid instead of choking on it.</li>
 * <li>The <b>context compressor</b> (LuV) squeezes the hot fluid back down: every
 * {@value #COMPRESS_INPUT_MB} mB in become {@value #COMPRESS_OUTPUT_MB} mB of compressed KV
 * Cache, at {@value #COMPRESS_CWUT} CWU/t and LuV power.</li>
 * <li>Compressed KV Cache flows back two ways: as the coldest cold-plate fill the room can run
 * ({@link LiquidDatacenterRating#COMPRESSED_KV_CACHE_EFFICIENCY}, the 功耗优化 half), and as the
 * router's cold-start reserve — a loading model drinks it and reloads twice as fast, the
 * 持续推理吞吐 half.</li>
 * </ul>
 */
public final class KvCacheRating {

    /** Hot KV fluid a resident router exhales per tick (mB/t), before the DeepThink bonus. */
    public static final int BASE_MB_PER_TICK = 8;

    /** A charged DeepThink pass keeps twice the attention state: the output doubles. */
    public static final double DEEPTHINK_MULTIPLIER = 2.0;

    /** Cold-start ticks a loading model advances per mB of compressed KV Cache it drinks. */
    public static final int COMPRESSED_MB_PER_EXTRA_TICK = 1;

    /** Hot KV fluid the context compressor takes per operation (mB). */
    public static final int COMPRESS_INPUT_MB = 100;

    /** Compressed KV Cache one operation gives back (mB) — a 4:1 squeeze. */
    public static final int COMPRESS_OUTPUT_MB = 25;

    /** CWU/t one context-compression operation drinks. */
    public static final int COMPRESS_CWUT = 16;

    private KvCacheRating() {}

    /** Hot KV fluid (mB/t) a resident router exhales with {@code deepThink} charged. */
    public static int productionMbPerTick(boolean deepThink) {
        return (int) Math.round(BASE_MB_PER_TICK * (deepThink ? DEEPTHINK_MULTIPLIER : 1.0));
    }

    /**
     * Cold-start ticks a loading model advances this tick: {@code base} ticks on its own, plus
     * one extra tick per mB of compressed KV Cache the model drank (bounded by {@code drankMb}).
     */
    public static int loadTicksAdvanced(int base, int drankMb) {
        return Math.max(0, base) + Math.max(0, drankMb) * COMPRESSED_MB_PER_EXTRA_TICK;
    }

    /** Compressed KV Cache (mB) coming back out of the compressor for {@code inputMb} hot mB. */
    public static int compressedOutput(int inputMb) {
        return inputMb / COMPRESS_INPUT_MB * COMPRESS_OUTPUT_MB;
    }

    /** The coolant fluid id of the compressed KV Cache material ({@code null}-safe). */
    public static boolean isCompressedKvCache(@Nullable String fluidId) {
        return fluidId != null &&
                (fluidId.endsWith(":compressed_kv_cache") || fluidId.endsWith(":compressed_kv_cache_"));
    }
}
