package dev.hypercluster.common.machine.cloud;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import dev.hypercluster.common.cloud.CloudModels;
import dev.hypercluster.common.cloud.CloudPricing;
import dev.hypercluster.common.cloud.CloudTokenLedger;
import dev.hypercluster.common.machine.datacenter.DatacenterFloorNetwork;
import dev.hypercluster.common.machine.datacenter.DatacenterOpticalNetwork;
import dev.hypercluster.common.model.AIModelDefinition;
import dev.hypercluster.common.model.AIModels;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

/**
 * 0.6.7 · hybrid cloud inference.
 *
 * <p>
 * The missing economic link between the two halves of the pack. Until 0.6.6 the closed-source camp
 * (the API satellite ground station, billed in Tokens) and the open-source camp (MoE routers, CWU/t,
 * VRAM) were two islands: a room with no spare compute simply could not run inference at all. This
 * class lets an <b>IV inference maintenance hatch</b> borrow a closed-source model instead — the
 * hatch keeps its 25% EU/t discount, its by-product chance bonus and its waived maintenance, but the
 * CWU/t it cannot find in the room is bought from the cloud in <b>Token batches</b>.
 *
 * <p>
 * <b>Connectivity.</b> The hatch must reach a <i>formed, online</i> {@link ApiSatelliteStationMachine}
 * one of exactly two ways, mirroring the physical wiring of a real machine room:
 *
 * <ul>
 * <li>{@code 同机房架空地板} — both controllers rest on one complete raised-floor room
 * ({@link DatacenterFloorNetwork#adjacentMembers});</li>
 * <li>{@code 物理光缆} — a real optical pipe run from the hatch's receiver to a computation
 * transmission hatch bolted onto the station
 * ({@link DatacenterOpticalNetwork#cableLinked}).</li>
 * </ul>
 *
 * <p>
 * <b>Billing contract.</b> One batch covers {@value #BATCH_TICKS} working ticks of inference for
 * one hatch and is priced by the station's own pipeline
 * ({@link CloudPricing#taskPrice}: tier × prompt-cache × batch-mode × altitude) and then multiplied
 * by the model's weather attenuation ({@link AIModels#weatherAttenuation}: rain ×1.5, thunder ×2.0,
 * and a {@code WEATHER_FRAGILE} model doubles it again). The batch is pre-deducted as one ledger
 * order when it starts, settled when its coverage is fully consumed, and pro-rata released (only the
 * ticks that really ran are charged) when the recipe stops early — a batch can never swallow Tokens.
 *
 * <p>
 * <b>Every closed-source trait is honoured.</b> A {@code LIFECYCLE} model that has passed its
 * Leaving-Soon countdown refuses new batches; {@code MORAL_REFUSAL} (GPT-1145 Multiverse) refuses
 * unless a jailbreak card is fitted in the hatch; {@code UNCENSORED} always serves;
 * {@code WEATHER_FRAGILE} pays the doubled weather penalty. The account's 429 concurrency ceiling
 * and a jailbreak ban both refuse the batch, and every refusal is reported as a {@link Status} the
 * hatch shows — and hands the work to the station's {@link LocalFallbackGatewayMachine} degradation
 * path rather than stalling the host.
 */
public final class HybridCloudInference {

    /** Ticks of inference one Token batch covers (2 s at 20 TPS). */
    public static final int BATCH_TICKS = 40;

    /** Recipe id of the hybrid service: part of the prompt-cache key. */
    public static final String RECIPE_ID = "hypercluster:hybrid_cloud_inference";

    /** Ticks between two walks of the room/cable network (a re-link also re-arms the plan). */
    public static final int RELINK_TICKS = 20;

    /**
     * Why a hatch is (not) served by the cloud right now. Every value except
     * {@link #NONE} and {@link #LINKED} is a refusal with its own translation key.
     */
    public enum Status {

        /** Nothing resolved yet (hatch just placed / not formed). */
        NONE,
        /** An online station is wired in and the account can pay for a batch. */
        LINKED,
        /** No formed station in the room and none at the far end of a cable. */
        NO_LINK,
        /** The station has no API credential card, so there is no account to bill. */
        NO_ACCOUNT,
        /** A 429 ban cooldown from tripped jailbreak mining blocks the whole account. */
        BANNED,
        /** The account already holds its tier's concurrent sessions (429). */
        RATE_LIMITED_429,
        /** The selected model is past its Leaving-Soon countdown and went offline. */
        MODEL_RETIRED,
        /** The model morally refuses this work and no jailbreak card is fitted. */
        REFUSED,
        /** The account balance cannot cover one batch. */
        INSUFFICIENT_FUNDS,
        /** The station's feed horn cannot see open sky, so the uplink is refused. */
        SKY_BLOCKED;

        /** True when the cloud may serve: the only status a request is granted on. */
        public boolean serving() {
            return this == LINKED;
        }

        /** Translation key of the status line. */
        public String key() {
            return "hypercluster.machine.iv_inference_hatch.cloud." + name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * One resolved uplink: the station serving a hatch, the account it bills, the model it dials and
     * which of the two wirings found it.
     */
    public record Uplink(ApiSatelliteStationMachine station, @Nullable UUID owner,
                         AIModelDefinition model, boolean viaCable) {}

    private HybridCloudInference() {}

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Connectivity //

    /**
     * Every formed satellite station this controller can reach: the same raised-floor room first,
     * then the far ends of its physical optical cables. Wired (cable) hits are de-duplicated.
     */
    public static List<ApiSatelliteStationMachine> stations(MultiblockControllerMachine host) {
        if (host == null || !host.isFormed() || !(host.getLevel() instanceof ServerLevel)) {
            return List.of();
        }
        Set<ApiSatelliteStationMachine> stations = new LinkedHashSet<>();
        stations.addAll(DatacenterFloorNetwork.adjacentMembers(host, ApiSatelliteStationMachine.class));
        stations.addAll(DatacenterOpticalNetwork.cableLinked(host, ApiSatelliteStationMachine.class));
        return List.copyOf(stations);
    }

    /**
     * The station that should serve {@code host}, or null when nothing is wired in.
     *
     * <p>
     * Ranking: a station with a bound account beats an unbound one (there is nothing to bill
     * otherwise), and a station in the same raised-floor room beats one at the end of a cable
     * (better latency). Stable over ties, so the hatch keeps using the uplink it resolved.
     */
    @Nullable
    public static Uplink resolve(MultiblockControllerMachine host) {
        if (host == null || !host.isFormed() || !(host.getLevel() instanceof ServerLevel)) {
            return null;
        }
        Uplink best = null;
        int bestScore = -1;
        for (var station : DatacenterFloorNetwork.adjacentMembers(host, ApiSatelliteStationMachine.class)) {
            int score = score(station) + 2;
            if (score > bestScore) {
                best = uplink(station, false);
                bestScore = score;
            }
        }
        for (var station : DatacenterOpticalNetwork.cableLinked(host, ApiSatelliteStationMachine.class)) {
            int score = score(station);
            if (score > bestScore) {
                best = uplink(station, true);
                bestScore = score;
            }
        }
        return best;
    }

    private static int score(ApiSatelliteStationMachine station) {
        if (!station.isFormed()) {
            return -1;
        }
        return station.accountOwner() != null ? 2 : 1;
    }

    private static Uplink uplink(ApiSatelliteStationMachine station, boolean viaCable) {
        return new Uplink(station, station.accountOwner(), station.selectedModel(), viaCable);
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Eligibility: the model's own traits decide whether a batch may run //

    /**
     * Evaluates every refusal in the order a player would hit them: wiring → account → sky →
     * model lifecycle → moral refusal → balance → 429 concurrency.
     *
     * @param jailbroken   true when a jailbreak card is fitted in the hatch
     * @param holdingBatch true when the hatch already holds a live batch for this account — its own
     *                     session must not be counted as someone else's 429 (otherwise the batch it
     *                     just bought would lock itself out on the very next tick)
     */
    public static Status status(@Nullable Uplink uplink, boolean jailbroken, boolean holdingBatch) {
        if (uplink == null) {
            return Status.NO_LINK;
        }
        ApiSatelliteStationMachine station = uplink.station();
        if (!station.isFormed()) {
            return Status.NO_LINK;
        }
        CloudTokenLedger ledger = station.ledgerOrNull();
        if (ledger == null) {
            return Status.NO_LINK; // client side: nothing to decide
        }
        UUID owner = station.accountOwner();
        if (owner == null) {
            return Status.NO_ACCOUNT;
        }
        if (!CloudPricing.hasOpenSky(station.getLevel(), station.hornPos())) {
            return Status.SKY_BLOCKED;
        }
        AIModelDefinition model = station.selectedModel();
        if (CloudModels.lifecycle(model, station.gameDay()) == CloudModels.Lifecycle.RETIRED) {
            return Status.MODEL_RETIRED;
        }
        if (ledger.isBanned(owner)) {
            return Status.BANNED;
        }
        if (model.has(AIModelDefinition.Trait.MORAL_REFUSAL) && !jailbroken) {
            return Status.REFUSED;
        }
        String key = cacheKey(uplink);
        if (ledger.balance(owner) < batchPrice(uplink, key != null && ledger.isCacheHit(owner, key))) {
            return Status.INSUFFICIENT_FUNDS;
        }
        if (!holdingBatch &&
                ledger.sessionCount(owner) >= CloudTokenLedger.slotsForSpent(ledger.totalSpent(owner))) {
            return Status.RATE_LIMITED_429;
        }
        return Status.LINKED;
    }

    ///////////////////////////////////////////////////////////////////////////////////////////////
    // Pricing //

    /**
     * The Token price of one batch: the station's own pipeline (tier × prompt cache × batch mode ×
     * altitude) times the model's weather attenuation. A weather-fragile model pays twice the rain /
     * thunder penalty, exactly as {@link AIModels#weatherAttenuation} defines it.
     */
    public static long batchPrice(Uplink uplink, boolean cacheHit) {
        ApiSatelliteStationMachine station = uplink.station();
        AIModelDefinition model = uplink.model();
        long base = CloudPricing.taskPrice(model.tokenCostPerRound(), station.selectedTier(), cacheHit,
                station.isBatchMode(), CloudPricing.highAltitudeBonus(station.getPos()));
        double weather = weatherAt(uplink);
        return Math.max(1L, Math.round(base * weather));
    }

    /** The live weather attenuation of this uplink (rain ×1.5, thunder ×2.0, fragile ×2 again). */
    public static double weatherAt(Uplink uplink) {
        ApiSatelliteStationMachine station = uplink.station();
        Level level = station.getLevel();
        if (level == null) {
            return 1.0;
        }
        return AIModels.weatherAttenuation(uplink.model(),
                CloudPricing.weatherAt(level, station.hornPos()));
    }

    /**
     * The prompt-cache key of one hatch's batch:
     * {@code (account, stationPos#hybrid, recipeId, modelId, tier)} — the second consecutive batch
     * of one key bills {@link CloudPricing#CACHE_RATE} (10%).
     */
    @Nullable
    public static String cacheKey(Uplink uplink) {
        if (uplink.owner() == null) {
            return null;
        }
        ApiSatelliteStationMachine station = uplink.station();
        return CloudTokenLedger.cacheKey(uplink.owner(),
                station.getPos().toShortString() + "#hybrid", RECIPE_ID,
                uplink.model().id().toString(), station.selectedTier());
    }
}
