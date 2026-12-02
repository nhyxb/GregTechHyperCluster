package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.function.Predicate;

/** Controller-side bus access bypasses the deliberately one-way automation capability. */
public final class MultiblockItemBuses {

    private MultiblockItemBuses() {}

    public static ItemStack take(MultiblockControllerMachine machine, Predicate<ItemStack> matches,
                                 int amount, boolean simulate) {
        for (var part : machine.getParts()) {
            if (part instanceof ItemBusPartMachine bus && bus.getInventory().handlerIO == IO.IN) {
                var inventory = bus.getInventory();
                for (int slot = 0; slot < inventory.getSlots(); slot++) {
                    if (matches.test(inventory.getStackInSlot(slot))) {
                        return inventory.extractItemInternal(slot, amount, simulate);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** Every stack currently sitting in the machine's item import buses, in bus / slot order. */
    public static java.util.List<ItemStack> imports(MultiblockControllerMachine machine) {
        java.util.List<ItemStack> stacks = new java.util.ArrayList<>();
        for (var part : machine.getParts()) {
            if (part instanceof ItemBusPartMachine bus && bus.getInventory().handlerIO == IO.IN) {
                var inventory = bus.getInventory();
                for (int slot = 0; slot < inventory.getSlots(); slot++) {
                    ItemStack stack = inventory.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        stacks.add(stack);
                    }
                }
            }
        }
        return stacks;
    }

    /**
     * 0.6.5 — the programmed-circuit configuration currently in any import bus of
     * {@code machine} (0 when none is inserted). Both storages are scanned: the bus's dedicated
     * ghost circuit slot ({@code getCircuitInventory()}) first — that is where a player's
     * ULV+ bus keeps the configured circuit — then the plain item slots.
     */
    public static int circuitConfig(MultiblockControllerMachine machine) {
        for (var part : machine.getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().handlerIO != IO.IN) {
                continue;
            }
            // The ghost circuit slot: one dedicated stack, always readable.
            var ghost = bus.getCircuitInventory();
            for (int slot = 0; slot < ghost.getSlots(); slot++) {
                ItemStack stack = ghost.getStackInSlot(slot);
                if (!stack.isEmpty() && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                    return IntCircuitBehaviour.getCircuitConfiguration(stack);
                }
            }
            // The plain item slots (an entity circuit inserted by automation).
            var inventory = bus.getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (!stack.isEmpty() && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                    return IntCircuitBehaviour.getCircuitConfiguration(stack);
                }
            }
        }
        return 0;
    }

    public static boolean export(MultiblockControllerMachine machine, ItemStack stack, boolean simulate) {
        return insert(machine, IO.OUT, stack, simulate);
    }

    /**
     * 0.6.6 · swaps one <b>freshly exported</b> unit of {@code item} — the first stack of that item
     * in an export bus that carries no NBT — for {@code stamped}. Settlement logics use it to
     * write a contract onto exactly the card a batch just produced, leaving older stamped stacks
     * alone. The stamped unit goes back into the first export slot that takes it; with every slot
     * full it is dropped in front of the controller rather than lost.
     */
    public static void swapFreshExport(MultiblockControllerMachine machine, Item item, ItemStack stamped) {
        for (var part : machine.getParts()) {
            if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().handlerIO != IO.OUT) {
                continue;
            }
            var inventory = bus.getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (!stack.is(item) || stack.hasTag()) {
                    continue;
                }
                if (inventory.extractItemInternal(slot, 1, false).isEmpty()) {
                    continue;
                }
                for (int target = 0; target < inventory.getSlots(); target++) {
                    if (inventory.insertItemInternal(target, stamped, false).isEmpty()) {
                        return;
                    }
                }
                if (machine.getLevel() != null && !machine.getLevel().isClientSide()) {
                    Block.popResource(machine.getLevel(), machine.getPos().relative(machine.getFrontFacing()),
                            stamped);
                }
                return;
            }
        }
    }

    public static boolean returnInput(MultiblockControllerMachine machine, ItemStack stack) {
        return insert(machine, IO.IN, stack, false);
    }

    private static boolean insert(MultiblockControllerMachine machine, IO direction, ItemStack stack,
                                  boolean simulate) {
        // Each settlement produces one item. Insert into one slot so failure cannot partially settle.
        for (var part : machine.getParts()) {
            if (part instanceof ItemBusPartMachine bus && bus.getInventory().handlerIO == direction) {
                var inventory = bus.getInventory();
                for (int slot = 0; slot < inventory.getSlots(); slot++) {
                    if (inventory.insertItemInternal(slot, stack, true).isEmpty()) {
                        return simulate || inventory.insertItemInternal(slot, stack, false).isEmpty();
                    }
                }
            }
        }
        return false;
    }
}
