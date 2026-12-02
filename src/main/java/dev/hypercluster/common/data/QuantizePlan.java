package dev.hypercluster.common.data;

import dev.hypercluster.common.item.OpenWeightModuleItem;

import javax.annotation.Nullable;

/**
 * 0.6.5 · the one-way quantisation ladder (pure, GameTest-assertable).
 *
 * <p>
 * The fine-tuning chamber quantises an open-weight module one step down the ladder
 * {@code FP16 -> INT8 -> INT4}; each step halves the deployment VRAM (see
 * {@link AIModelDefinition#vramForQuantized}) at a small inference-quality cost. The ladder is
 * strictly one-way: quantising never restores lost precision, so an INT8 module can become INT4
 * but never FP16 again.
 */
public final class QuantizePlan {

    /** Recipe data key: the quant level this recipe produces ({@code hc_quant} value). */
    public static final String QUANT_DATA = "hc_quant_target";

    /** Recipe data key: the quant level the source module must already carry. */
    public static final String QUANT_FROM_DATA = "hc_quant_from";

    /** Circuit configuration the INT8 step runs under. */
    public static final int CIRCUIT_INT8 = 7;

    /** Circuit configuration the INT4 step runs under. */
    public static final int CIRCUIT_INT4 = 8;

    private QuantizePlan() {}

    /**
     * The quant level one step below {@code quant}, or {@code null} when the level is already
     * the bottom of the ladder (INT4) or unknown — the one-way contract: never back up.
     */
    @Nullable
    public static String nextLevel(@Nullable String quant) {
        if (OpenWeightModuleItem.QUANT_FP16.equals(quant)) {
            return OpenWeightModuleItem.QUANT_INT8;
        }
        if (OpenWeightModuleItem.QUANT_INT8.equals(quant)) {
            return OpenWeightModuleItem.QUANT_INT4;
        }
        return null;
    }
}
