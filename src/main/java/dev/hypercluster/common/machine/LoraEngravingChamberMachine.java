package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import dev.hypercluster.common.item.OpenWeightModuleItem;

/** Projects a beam from the suspended engraving head onto the filter stage. */
public class LoraEngravingChamberMachine extends WorkableElectricMultiblockMachine {

    public LoraEngravingChamberMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public void animateTick(RandomSource random) {
        super.animateTick(random);
        if (getRenderState().getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != RecipeLogic.Status.WORKING) {
            return;
        }
        // The two open blocks below the head end at the top face of the filter stage.
        for (int i = 0; i < 3; i++) {
            double x = getPos().getX() + 0.5 + (random.nextDouble() - 0.5) * 0.16;
            double y = getPos().getY() - 0.1 - random.nextDouble() * 1.8;
            double z = getPos().getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.16;
            // Both vanilla glow providers scale the supplied speed by 0.01.
            getLevel().addParticle(random.nextBoolean() ? ParticleTypes.SCRAPE : ParticleTypes.WAX_ON,
                    x, y, z, 0.0, -10.0, 0.0);
        }
    }

    /**
     * 0.6.5 — the open-weight module still sitting in the machine's import slots (the source a
     * quantise recipe clones its identity from), or {@link ItemStack#EMPTY}.
     */
    public ItemStack findWeightTemplate() {
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return ItemStack.EMPTY;
        }
        for (var handlerList : capabilities.getOrDefault(IO.IN, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv) {
                    for (int slot = 0; slot < inv.getSlots(); slot++) {
                        ItemStack stack = inv.getStackInSlot(slot);
                        if (stack.getItem() instanceof OpenWeightModuleItem) {
                            return stack;
                        }
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** 0.6.5 — every open-weight module the chamber just exported (for the quantise stamp). */
    public java.util.List<ItemStack> exportedWeightModules() {
        java.util.List<ItemStack> found = new java.util.ArrayList<>();
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return found;
        }
        for (var handlerList : capabilities.getOrDefault(IO.OUT, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv) {
                    for (int slot = 0; slot < inv.getSlots(); slot++) {
                        ItemStack stack = inv.getStackInSlot(slot);
                        if (stack.getItem() instanceof OpenWeightModuleItem) {
                            found.add(stack);
                        }
                    }
                }
            }
        }
        return found;
    }

    /**
     * 0.6.5 — stamps {@code target} (the recipe's quant level) onto every open-weight module in
     * the export slots, cloning {@code template}'s identity first (one-way ladder, see
     * {@link dev.hypercluster.common.data.QuantizePlan}).
     */
    public void stampQuantizedWeights(ItemStack template, String target) {
        var capabilities = getCapabilitiesProxy();
        if (capabilities == null) {
            return;
        }
        for (var handlerList : capabilities.getOrDefault(IO.OUT, java.util.Collections.emptyList())) {
            for (var handler : handlerList.getHandlersFlat()) {
                if (!(handler instanceof net.minecraftforge.items.IItemHandlerModifiable inv)) {
                    continue;
                }
                for (int slot = 0; slot < inv.getSlots(); slot++) {
                    ItemStack stack = inv.getStackInSlot(slot);
                    if (stack.getItem() instanceof OpenWeightModuleItem) {
                        inv.setStackInSlot(slot, OpenWeightModuleItem.quantize(
                                OpenWeightModuleItem.cloneIdentity(template, stack), target));
                    }
                }
            }
        }
    }
}
