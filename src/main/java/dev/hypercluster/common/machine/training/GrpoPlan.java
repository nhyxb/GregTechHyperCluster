package dev.hypercluster.common.machine.training;

import dev.hypercluster.common.item.OpenWeightModuleItem;
import dev.hypercluster.common.model.AIModelDefinition;

import javax.annotation.Nullable;

/**
 * 0.6.8 · the GRPO self-play post-training contract (pure, GameTest-assertable).
 *
 * <p>
 * A tensor pretraining cluster can also run <b>GRPO reinforcement rounds</b> against weights it
 * already has: instead of a dataset, an {@code open_weight_module} goes into the import bus and
 * the cluster plays the model against itself for a full round, spending the same hard budgets a
 * training run does — EU/t, CWU/t, coolant and a real VRAM reservation in the memory cabinets.
 *
 * <p>
 * Each finished round stamps one reinforcement level (NBT {@value OpenWeightModuleItem#GRPO_TAG},
 * up to {@value #MAX_LEVEL}, persisted with the module) onto the weights. A deployed reinforced
 * model earns a better inference bonus from the industrial inference plans: the by-product chance
 * ceiling and the EU/t discount both rise per level ({@link #chanceBonus(int)},
 * {@link #discountBonus(int)}) — that is the raised 推理加成上限 the rounds buy.
 *
 * <p>
 * Reinforcement is honest work: the level never decays, never transfers between modules and is
 * always visible in the module's tooltip.
 */
public final class GrpoPlan {

    /** One GRPO round on a 16 TB model takes this many ticks (scaled by model volume). */
    public static final int BASE_ROUND_TICKS = 1200;

    /** Reinforcement levels a module can carry (0 = untrained, MAX = fully self-played). */
    public static final int MAX_LEVEL = 3;

    /** By-product chance bonus (percentage points) per reinforcement level. */
    public static final int CHANCE_BONUS_PER_LEVEL = 25;

    /** EU/t discount (percentage points) per reinforcement level, on top of the base plan. */
    public static final int DISCOUNT_BONUS_PER_LEVEL = 4;

    /** Highest EU/t discount the plan pipeline may resolve to (aligned chip + GRPO headroom). */
    public static final int MAX_DISCOUNT = 60;

    private GrpoPlan() {}

    /** Clamps a raw level to {@code 0..MAX_LEVEL}. */
    public static int clampLevel(int level) {
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    /** The next level after {@code level}, capped at {@value #MAX_LEVEL}. */
    public static int nextLevel(int level) {
        return Math.min(MAX_LEVEL, clampLevel(level) + 1);
    }

    /** True when {@code level} can still be raised. */
    public static boolean canReinforce(int level) {
        return clampLevel(level) < MAX_LEVEL;
    }

    /**
     * Ticks one GRPO round takes on {@code model}: the base self-play round scaled by the
     * model's VRAM volume, exactly like a pretraining run (a 64 TB model plays 4× longer).
     */
    public static int roundTicks(@Nullable AIModelDefinition model) {
        if (model == null) {
            return BASE_ROUND_TICKS;
        }
        return Math.max(1, Math.round(BASE_ROUND_TICKS * model.vramTerabytes() / 16.0f));
    }

    /** By-product chance bonus (percentage points) a deployed {@code level}-reinforced model adds. */
    public static int chanceBonus(int level) {
        return clampLevel(level) * CHANCE_BONUS_PER_LEVEL;
    }

    /** EU/t discount (percentage points) a deployed {@code level}-reinforced model adds. */
    public static int discountBonus(int level) {
        return clampLevel(level) * DISCOUNT_BONUS_PER_LEVEL;
    }

    /** The VRAM (TB) a GRPO round reserves: the same 体量差异化 footprint a training run books. */
    public static int roundVram(@Nullable AIModelDefinition model) {
        return TrainingRating.scaledJobVram(model);
    }
}
