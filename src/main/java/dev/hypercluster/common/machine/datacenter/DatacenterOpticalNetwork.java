package dev.hypercluster.common.machine.datacenter;

import com.gregtechceu.gtceu.api.capability.IOpticalComputationHatch;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.machine.multiblock.part.OpticalComputationHatchMachine;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import dev.hypercluster.common.machine.model.MoeRouterRackMachine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Combines the local plinth index with GTCEu's directed, cached optical pipe routes. */
public final class DatacenterOpticalNetwork {

    private DatacenterOpticalNetwork() {}

    public record Link(MetaMachine source, IOpticalComputationProvider provider) {

        private boolean visited(Collection<IOpticalComputationProvider> seen) {
            return seen.contains(provider) ||
                    source instanceof IOpticalComputationProvider direct && seen.contains(direct);
        }
    }

    public static List<Link> providers(MultiblockControllerMachine machine, boolean useRoomSwitch) {
        if (!machine.isFormed()) {
            return List.of();
        }

        Map<MetaMachine, Link> links = new LinkedHashMap<>();
        for (Link link : roomProviders(DatacenterFloorNetwork.members(machine, MultiblockControllerMachine.class),
                useRoomSwitch)) {
            links.put(link.source(), link);
        }
        for (Link link : opticalInputs(machine)) {
            links.putIfAbsent(link.source(), link);
        }
        return List.copyOf(links.values());
    }

    static List<Link> floorProviders(MultiblockControllerMachine machine) {
        if (!machine.isFormed()) {
            return List.of();
        }
        return roomProviders(DatacenterFloorNetwork.adjacentMembers(machine, MultiblockControllerMachine.class), true);
    }

    private static List<Link> roomProviders(List<MultiblockControllerMachine> members, boolean useRoomSwitch) {
        if (useRoomSwitch) {
            for (var member : members) {
                if (member instanceof OpticalFabricSwitchMachine fabric) {
                    return List.of(new Link(fabric, fabric));
                }
            }
        }
        List<Link> racks = new ArrayList<>();
        for (var member : members) {
            if (member instanceof AirCooledComputeRackMachine rack) {
                racks.add(new Link(rack, rack));
            }
        }
        for (var member : members) {
            if (member instanceof LiquidCooledComputeRackMachine rack) {
                racks.add(new Link(rack, rack));
            }
        }
        return racks;
    }

    private static List<Link> opticalInputs(MultiblockControllerMachine machine) {
        if (!(machine.getLevel() instanceof ServerLevel level) || !machine.isFormed()) {
            return List.of();
        }

        Map<MetaMachine, Link> links = new LinkedHashMap<>();
        for (var part : machine.getParts()) {
            if (!(part instanceof OpticalComputationHatchMachine receiver) || receiver.isTransmitter()) {
                continue;
            }
            for (Direction side : Direction.values()) {
                var pipePos = receiver.getPos().relative(side);
                var towardReceiver = side.getOpposite();
                if (!level.hasChunkAt(pipePos) ||
                        !(level.getBlockEntity(pipePos) instanceof OpticalPipeBlockEntity pipe) ||
                        !pipe.isConnected(towardReceiver)) {
                    continue;
                }
                var net = pipe.getOpticalPipeNet();
                var route = net == null ? null : net.getNetData(pipePos, towardReceiver);
                if (route == null || !route.getTargetPipe().isConnected(route.getTargetFacing())) {
                    continue;
                }
                var targetPos = route.getTargetPipePos().relative(route.getTargetFacing());
                if (!level.hasChunkAt(targetPos) ||
                        !(level.getBlockEntity(targetPos) instanceof IMachineBlockEntity holder) ||
                        !(holder.getMetaMachine() instanceof OpticalComputationHatchMachine transmitter) ||
                        !transmitter.isTransmitter()) {
                    continue;
                }
                var endpoint = route.getComputationHatch();
                if (!(endpoint instanceof IOpticalComputationHatch nativeHatch) || !nativeHatch.isTransmitter()) {
                    continue;
                }
                for (var controller : transmitter.getControllers()) {
                    if (controller.isFormed() && controller.self() != machine) {
                        var source = controller.self();
                        links.putIfAbsent(source, new Link(source, endpoint));
                    }
                }
            }
        }
        return List.copyOf(links.values());
    }

    public static List<MoeRouterRackMachine> modelRouters(MultiblockControllerMachine machine) {
        Set<MoeRouterRackMachine> routers = new LinkedHashSet<>();
        collectRouters(machine, routers, new LinkedHashSet<>());
        return List.copyOf(routers);
    }

    /**
     * 0.6.7 · controllers of {@code type} reachable from {@code machine} over a <b>physical
     * optical cable</b>: a receiver hatch of this machine, a connected optical pipe run, and a
     * transmission hatch on the far structure — recursively through forwarding fabric switches.
     *
     * <p>
     * This is the wired counterpart of {@link DatacenterFloorNetwork#adjacentMembers}: the raised
     * floor connects machines that share one room, a cable connects machines that do not.
     */
    public static <T extends MultiblockControllerMachine> List<T> cableLinked(MultiblockControllerMachine machine,
                                                                              Class<T> type) {
        Set<T> found = new LinkedHashSet<>();
        collectCableLinked(machine, type, found, new LinkedHashSet<>());
        return List.copyOf(found);
    }

    private static <T extends MultiblockControllerMachine> void collectCableLinked(MultiblockControllerMachine machine,
                                                                                   Class<T> type, Set<T> found,
                                                                                   Set<MultiblockControllerMachine> visited) {
        if (!machine.isFormed() || !visited.add(machine)) {
            return;
        }
        for (Link link : opticalInputs(machine)) {
            if (type.isInstance(link.source())) {
                T match = type.cast(link.source());
                if (match.isFormed()) {
                    found.add(match);
                }
            } else if (link.source() instanceof OpticalFabricSwitchMachine fabric && fabric.canForward()) {
                collectCableLinked(fabric, type, found, visited);
            }
        }
    }

    private static void collectRouters(MultiblockControllerMachine machine, Set<MoeRouterRackMachine> routers,
                                       Set<MultiblockControllerMachine> visited) {
        if (!visited.add(machine)) {
            return;
        }
        routers.addAll(DatacenterFloorNetwork.adjacentMembers(machine, MoeRouterRackMachine.class));
        for (Link link : opticalInputs(machine)) {
            if (link.source() instanceof MoeRouterRackMachine router) {
                routers.add(router);
            } else if (link.source() instanceof OpticalFabricSwitchMachine fabric && fabric.canForward()) {
                collectRouters(fabric, routers, visited);
            }
        }
    }

    public static int capacity(List<Link> links, Collection<IOpticalComputationProvider> seen) {
        int total = 0;
        for (Link link : links) {
            if (!link.visited(seen)) {
                total += link.provider().getMaxCWUt(seen);
            }
        }
        return total;
    }

    public static int request(List<Link> links, int demand, boolean simulate,
                              Collection<IOpticalComputationProvider> seen) {
        int remaining = demand;
        for (Link link : links) {
            if (remaining <= 0) {
                break;
            }
            if (!link.visited(seen)) {
                remaining -= link.provider().requestCWUt(remaining, simulate, seen);
            }
        }
        return demand - remaining;
    }

    public static int available(MultiblockControllerMachine machine) {
        return capacity(providers(machine, true), new ArrayList<>());
    }

    public static int request(MultiblockControllerMachine machine, int demand, boolean simulate) {
        return request(providers(machine, true), demand, simulate, new ArrayList<>());
    }

    public static List<VramStorageRackMachine> memoryRacks(MultiblockControllerMachine machine) {
        Set<VramStorageRackMachine> memory = new LinkedHashSet<>();
        collectMemory(machine, memory, new LinkedHashSet<>());
        // A consumer can receive a source room through its local switch's optical uplinks.
        if (!(machine instanceof OpticalFabricSwitchMachine)) {
            var switches = DatacenterFloorNetwork.members(machine, OpticalFabricSwitchMachine.class);
            if (!switches.isEmpty()) {
                collectMemory(switches.get(0), memory, new LinkedHashSet<>(List.of(machine)));
            }
        }
        return List.copyOf(memory);
    }

    private static void collectMemory(MultiblockControllerMachine machine, Set<VramStorageRackMachine> memory,
                                      Set<MultiblockControllerMachine> seen) {
        if (!machine.isFormed() || !seen.add(machine)) {
            return;
        }
        memory.addAll(DatacenterFloorNetwork.members(machine, VramStorageRackMachine.class));
        for (Link link : opticalInputs(machine)) {
            if (link.source() instanceof OpticalFabricSwitchMachine fabric && fabric.canForward()) {
                collectMemory(fabric, memory, seen);
            }
        }
    }
}
