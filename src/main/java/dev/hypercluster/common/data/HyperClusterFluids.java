package dev.hypercluster.common.data;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.event.MaterialEvent;
import com.gregtechceu.gtceu.api.data.chemical.material.event.MaterialRegistryEvent;

import net.minecraftforge.eventbus.api.IEventBus;

import dev.hypercluster.HyperCluster;

public final class HyperClusterFluids {

    private HyperClusterFluids() {}

    public static Material HOT_PCB_COOLANT;

    /** 0.6.8 — the hot fluid a busy MoE router exhales while serving long-context inference. */
    public static Material KV_CACHE_THERMAL;

    /** 0.6.8 — the same cache after the context compressor squeezed it back down. */
    public static Material COMPRESSED_KV_CACHE;

    public static void registerListeners(IEventBus bus) {
        bus.addListener(HyperClusterFluids::registerRegistry);
        bus.addListener(HyperClusterFluids::registerMaterials);
    }

    private static void registerRegistry(MaterialRegistryEvent event) {
        GTCEuAPI.materialManager.createRegistry(HyperCluster.MOD_ID);
    }

    private static void registerMaterials(MaterialEvent event) {
        HOT_PCB_COOLANT = new Material.Builder(HyperCluster.id("hot_pcb_coolant"))
                .fluid()
                .color(0xD56A36)
                .langValue("Hot PCB Coolant")
                .buildAndRegister();
        // 0.6.8 — KV Cache thermal fluid: heavy attention traffic comes out of the router hot.
        KV_CACHE_THERMAL = new Material.Builder(HyperCluster.id("kv_cache_thermal_fluid"))
                .fluid()
                .color(0x8A4FBF)
                .langValue("KV Cache Thermal Fluid")
                .buildAndRegister();
        // 0.6.8 — compressed KV Cache: dense, cool, and premium cold-plate fill (see
        // LiquidDatacenterRating#coolantEfficiency) plus the router's fast cold-start reserve.
        COMPRESSED_KV_CACHE = new Material.Builder(HyperCluster.id("compressed_kv_cache"))
                .fluid()
                .color(0x4FA3BF)
                .langValue("Compressed KV Cache")
                .buildAndRegister();
    }
}
