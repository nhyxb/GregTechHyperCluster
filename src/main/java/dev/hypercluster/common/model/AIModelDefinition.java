package dev.hypercluster.common.model;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.item.LoraCardItem;
import dev.hypercluster.common.item.OpenWeightModuleItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

/**
 * 0.6.1 · the data-driven AI model registry.
 *
 * <p>
 * Every model in the pack is one {@link AIModelDefinition}: an identity, a deployment camp
 * ({@link Camp#LOCAL open-source weights} or {@link Camp#API closed-source cloud}), the VRAM and
 * CWU/t it costs, the Token billing formula it uses, its domain tags and its event hooks.
 *
 * <p>
 * <b>Camps decide who pays.</b> A {@link Camp#LOCAL} model is the identity of an
 * {@code open_weight_module} produced by the tensor pretraining cluster: it is deployed into the
 * MoE router rack, consumes cluster VRAM and CWU/t, and is billed <b>zero Tokens</b>. A
 * {@link Camp#API} model never occupies local VRAM at all — it is dialled through the API
 * satellite ground station and billed in Tokens per round.
 *
 * <p>
 * <b>This is a runtime registry, not a Minecraft registry.</b> Definitions are declared once in
 * {@link AIModels} and looked up by id; the JSON-driven pass later in this version re-uses the same
 * objects. Keeping them out of the vanilla registry means a datapack-less install still has every
 * model, and a GameTest can assert the whole catalog without a world.
 */
public final class AIModelDefinition {

    /** Which camp the model belongs to, which decides how it is paid for. */
    public enum Camp {
        /** Open weights: deployed locally, zero Tokens, consumes cluster VRAM + CWU/t. */
        LOCAL,
        /** Closed-source: dialled over the API station, zero local VRAM, billed in Tokens. */
        API
    }

    /**
     * 0.6.6 · the open-weight family a model descends from. A LoRA card is engraved for exactly
     * one family and only takes effect in a router deploying that family (插到其他家族无效).
     */
    public enum Family {

        QWEN("qwen"),
        DEEPSEEK("deepseek"),
        GLM("glm");

        private final String id;

        Family(String id) {
            this.id = id;
        }

        /** The id stored in a LoRA card's {@code hc_family} tag. */
        public String id() {
            return id;
        }

        /** Translation key of the family's display name. */
        public String displayKey() {
            return "hypercluster.model.family." + id;
        }

        /** The family with the given tag id, or {@link #QWEN} for an unknown / legacy id. */
        public static Family byId(@Nullable String id) {
            Family exact = exact(id);
            return exact == null ? QWEN : exact;
        }

        /** The family with the given tag id, or {@code null} when the id is unknown. */
        @Nullable
        public static Family exact(@Nullable String id) {
            if (id != null) {
                for (Family family : values()) {
                    if (family.id.equals(id)) {
                        return family;
                    }
                }
            }
            return null;
        }
    }

    /** Feature flags a model may carry. Each one is honoured by a named machine hook. */
    public enum Trait {
        /** Supports the Llama-style LoRA extension slots in the MoE router rack. */
        LORA_SLOTS,
        /** MoE sparse activation: only {@code sparseCwuPercent}% of the nominal CWU/t is billed. */
        MOE_SPARSE,
        /** Unlocks the DeepThink charge switch (adversarial by-products forced to 100%). */
        DEEP_THINK,
        /** Machine-room inspection: brownout auto-protective sleep and waived maintenance. */
        ROOM_INSPECTION,
        /** Agent tool calls: stops / restarts associated multiblocks on jam or starvation. */
        AGENT_TOOL_CALLS,
        /** Chemistry noise suppression: cheaper reagents on chemical recipes. */
        CHEM_NOISE_SUPPRESSION,
        /** Hard zero hallucination; also waives maintenance entirely. */
        ZERO_HALLUCINATION,
        /** Carries a Leaving-Soon retirement countdown. */
        LIFECYCLE,
        /** Highest Token price for the best reagent savings and by-product bonus. */
        MAX_REAGENT_SAVING,
        /** Refuses whitelisted dangerous chemistry rounds (morally grey trigger). */
        MORAL_REFUSAL,
        /** Completely uncensored: runs dangerous rounds without a jailbreak card. */
        UNCENSORED,
        /** Weather attenuation and duration penalty doubled (rain / thunder). */
        WEATHER_FRAGILE
    }

    private final ResourceLocation id;
    private final String displayKey;
    private final Camp camp;
    private final Family family;
    private final int vramTerabytes;
    private final int cwuPerTick;
    private final long tokenCostPerRound;
    private final List<String> domainTags;
    private final List<Trait> traits;
    private final int loraSlots;
    private final int loraVramTerabytes;
    private final int loraCwuPerTick;
    private final int deepThinkVramTerabytes;
    private final int sparseCwuPercent;
    private final double fallbackSlowdown;

    private AIModelDefinition(Builder builder) {
        this.id = builder.id;
        this.displayKey = builder.displayKey;
        this.camp = builder.camp;
        this.family = builder.family;
        this.vramTerabytes = builder.vramTerabytes;
        this.cwuPerTick = builder.cwuPerTick;
        this.tokenCostPerRound = builder.tokenCostPerRound;
        this.domainTags = List.copyOf(builder.domainTags);
        this.traits = List.copyOf(builder.traits);
        this.loraSlots = builder.loraSlots;
        this.loraVramTerabytes = builder.loraVramTerabytes;
        this.loraCwuPerTick = builder.loraCwuPerTick;
        this.deepThinkVramTerabytes = builder.deepThinkVramTerabytes;
        this.sparseCwuPercent = builder.sparseCwuPercent;
        this.fallbackSlowdown = builder.fallbackSlowdown;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Identity & camp //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public ResourceLocation id() {
        return id;
    }

    public String displayKey() {
        return displayKey;
    }

    public Camp camp() {
        return camp;
    }

    public boolean isLocal() {
        return camp == Camp.LOCAL;
    }

    public boolean isApi() {
        return camp == Camp.API;
    }

    /** 0.6.6 — the open-weight family (the LoRA cards this model can take). */
    public Family family() {
        return family;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Cost model //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    /** VRAM the model occupies while loaded (TB). API models never occupy local VRAM. */
    public int vramTerabytes() {
        return isApi() ? 0 : vramTerabytes;
    }

    /** Nominal CWU/t the model demands before the MoE sparse discount. */
    public int cwuPerTick() {
        return cwuPerTick;
    }

    /** CWU/t actually billed: MoE-sparse models only pay {@code sparseCwuPercent}%. */
    public int billedCwuPerTick() {
        if (!has(Trait.MOE_SPARSE) || sparseCwuPercent <= 0) {
            return cwuPerTick;
        }
        return Math.max(1, Math.round(cwuPerTick * sparseCwuPercent / 100.0f));
    }

    /** Tokens one API round of this model costs before any discount. */
    public long tokenCostPerRound() {
        return isApi() ? tokenCostPerRound : 0L;
    }

    /** Extra VRAM DeepThink reserves while charged (TB); 0 for models without the trait. */
    public int deepThinkVramTerabytes() {
        return has(Trait.DEEP_THINK) ? deepThinkVramTerabytes : 0;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // LoRA extension (Qwen-style) //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public int loraSlots() {
        return has(Trait.LORA_SLOTS) ? loraSlots : 0;
    }

    public int loraVramTerabytes() {
        return has(Trait.LORA_SLOTS) ? loraVramTerabytes : 0;
    }

    public int loraCwuPerTick() {
        return has(Trait.LORA_SLOTS) ? loraCwuPerTick : 0;
    }

    /**
     * Total VRAM for a loaded instance with {@code loras} LoRA cards and optional DeepThink.
     * The single place every VRAM gate must ask, so OOM can never drift between machines.
     */
    public int vramFor(int loras, boolean deepThink) {
        int total = vramTerabytes();
        int cards = Math.min(Math.max(0, loras), loraSlots());
        total += cards * loraVramTerabytes();
        if (deepThink) {
            total += deepThinkVramTerabytes();
        }
        return total;
    }

    /**
     * 0.6.6 · VRAM for a loaded instance carrying the given LoRA <b>cards</b>. Only cards that
     * fit the slots count, and each card is priced by its own rank and domain spread
     * ({@link LoraCardItem#vramTerabytes}); a stack that is not a card counts as one plain card.
     */
    public int vramFor(java.util.List<ItemStack> loras, boolean deepThink) {
        int total = vramTerabytes();
        int cards = Math.min(loras.size(), loraSlots());
        for (int index = 0; index < cards; index++) {
            total += LoraCardItem.vramTerabytes(loras.get(index), loraVramTerabytes());
        }
        if (deepThink) {
            total += deepThinkVramTerabytes();
        }
        return total;
    }

    /**
     * 0.6.5 — quantisation-aware VRAM: the deployment cost of a module whose weights were
     * exported at {@code quant} ({@code fp16}/{@code int8}/{@code int4}). Each step down halves
     * the footprint (FP16 → INT8 halves it, INT8 → INT4 halves it again); LoRA and DeepThink
     * reserves quantise with the base weights. {@code deepThink} is ignored at INT4 — the
     * quantiser prunes the reflection head, so INT4 never reserves DeepThink VRAM.
     */
    public int vramForQuantized(int loras, boolean deepThink, String quant) {
        return quantize(vramFor(loras, suppressDeepThink(deepThink, quant)), quant);
    }

    /** 0.6.6 · {@link #vramForQuantized(int, boolean, String)} for a list of concrete LoRA cards. */
    public int vramForQuantized(java.util.List<ItemStack> loras, boolean deepThink, String quant) {
        return quantize(vramFor(loras, suppressDeepThink(deepThink, quant)), quant);
    }

    /** INT4 prunes the reflection head, so it never reserves DeepThink VRAM (0.6.5 contract). */
    private static boolean suppressDeepThink(boolean deepThink, String quant) {
        return OpenWeightModuleItem.QUANT_INT4.equals(quant) ? false : deepThink;
    }

    private static int quantize(int total, String quant) {
        if (OpenWeightModuleItem.QUANT_INT8.equals(quant)) {
            return Math.max(1, (total + 1) / 2);
        }
        if (OpenWeightModuleItem.QUANT_INT4.equals(quant)) {
            return Math.max(1, (total + 3) / 4);
        }
        return total;
    }

    /**
     * The local-fallback slowdown multiplier: how much slower the fallback gateway's local run is
     * than the cloud round. A local model bound to the gateway behaves better than no model at all.
     */
    public double fallbackSlowdown() {
        return fallbackSlowdown > 0 ? fallbackSlowdown : 4.0;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Domains & traits //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public List<String> domainTags() {
        return domainTags;
    }

    public boolean servesDomain(String domain) {
        return domain != null && domainTags.contains(domain);
    }

    public List<Trait> traits() {
        return traits;
    }

    public boolean has(Trait trait) {
        return traits.contains(trait);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Builder //
    ///////////////////////////////////////////////////////////////////////////////////////////////

    public static Builder builder(String path, String displayKey, Camp camp) {
        return new Builder(path, displayKey, camp);
    }

    /** Fluent builder; every default is the "no special behaviour" case. */
    public static final class Builder {

        private final ResourceLocation id;
        private final String displayKey;
        private final Camp camp;
        private Family family = Family.QWEN;
        private int vramTerabytes;
        private int cwuPerTick;
        private long tokenCostPerRound;
        private final List<String> domainTags = new ArrayList<>();
        private final List<Trait> traits = new ArrayList<>();
        private int loraSlots;
        private int loraVramTerabytes;
        private int loraCwuPerTick;
        private int deepThinkVramTerabytes;
        private int sparseCwuPercent = 100;
        private double fallbackSlowdown;

        private Builder(String path, String displayKey, Camp camp) {
            this.id = new ResourceLocation("hypercluster", path);
            this.displayKey = displayKey;
            this.camp = camp;
        }

        public Builder vram(int terabytes) {
            this.vramTerabytes = terabytes;
            return this;
        }

        public Builder cwu(int perTick) {
            this.cwuPerTick = perTick;
            return this;
        }

        public Builder tokens(long perRound) {
            this.tokenCostPerRound = perRound;
            return this;
        }

        public Builder domains(String... tags) {
            Collections.addAll(this.domainTags, tags);
            return this;
        }

        public Builder traits(Trait... flags) {
            Collections.addAll(this.traits, flags);
            return this;
        }

        public Builder loraSlots(int slots, int vramTerabytes, int cwuPerTick) {
            this.loraSlots = slots;
            this.loraVramTerabytes = vramTerabytes;
            this.loraCwuPerTick = cwuPerTick;
            return this;
        }

        public Builder deepThinkVram(int terabytes) {
            this.deepThinkVramTerabytes = terabytes;
            return this;
        }

        /** MoE sparse activation: bill only this percentage of the nominal CWU/t. */
        public Builder sparseCwuPercent(int percent) {
            this.sparseCwuPercent = percent;
            return this;
        }

        /** Local-fallback slowdown multiplier for this model (default 4.0 = no model). */
        public Builder fallbackSlowdown(double multiplier) {
            this.fallbackSlowdown = multiplier;
            return this;
        }

        /** 0.6.6 — the open-weight family whose LoRA cards this model accepts. */
        public Builder family(Family family) {
            this.family = family;
            return this;
        }

        public AIModelDefinition build() {
            return new AIModelDefinition(this);
        }
    }

    @Override
    public String toString() {
        return "AIModelDefinition[" + id + ", " + camp + ", " + vramTerabytes() + "TB, " +
                billedCwuPerTick() + " CWU/t]";
    }

    /** Order-preserving index of the registry, used by machine cycling buttons. */
    public static final class Catalog {

        private final Map<ResourceLocation, AIModelDefinition> byId = new LinkedHashMap<>();

        public Catalog add(AIModelDefinition definition) {
            byId.put(definition.id(), definition);
            return this;
        }

        public AIModelDefinition get(ResourceLocation id) {
            return byId.get(id);
        }

        public AIModelDefinition get(String id) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            return key == null ? null : byId.get(key);
        }

        public List<AIModelDefinition> all() {
            return List.copyOf(byId.values());
        }

        public List<AIModelDefinition> ofCamp(Camp camp) {
            return byId.values().stream().filter(d -> d.camp() == camp).toList();
        }

        public int size() {
            return byId.size();
        }

        public AIModelDefinition byIndex(int index, Camp camp) {
            List<AIModelDefinition> pool = ofCamp(camp);
            if (pool.isEmpty()) {
                return null;
            }
            return pool.get(Math.floorMod(index, pool.size()));
        }
    }
}
