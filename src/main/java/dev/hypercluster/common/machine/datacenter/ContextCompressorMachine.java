package dev.hypercluster.common.machine.datacenter;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockDisplayText;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.lowdragmc.lowdraglib.gui.widget.Widget;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import dev.hypercluster.common.data.HyperClusterFluids;
import dev.hypercluster.common.machine.MachineUi;

import java.util.List;

import javax.annotation.Nullable;

/**
 * 0.6.8 · the context compressor controller ({@code hypercluster:context_compressor}).
 *
 * <p>
 * A plain recipe machine at heart — hot KV Cache in, compressed KV Cache out, CWU/t and LuV
 * power through the standard hatch capabilities — but with the addon's status-display contract:
 * the same {@link MachineUi} page and display text every other machine-room multiblock shows,
 * plus the compression economics read off the current recipe.
 */
public class ContextCompressorMachine extends WorkableElectricMultiblockMachine {

    public ContextCompressorMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public boolean keepSubscribing() {
        // Joining an optical network or bringing its provider online does not notify recipe logic.
        return isFormed();
    }

    /** The hot KV Cache (mB) the current (or last) recipe squeezed, or 0. */
    public int currentIntakeMb() {
        GTRecipe recipe = recipeLogic.getLastRecipe();
        return fluidAmount(recipe, true);
    }

    /** The compressed KV Cache (mB) the current (or last) recipe returns. */
    public int currentOutputMb() {
        GTRecipe recipe = recipeLogic.getLastRecipe();
        return fluidAmount(recipe, false);
    }

    private static int fluidAmount(@Nullable GTRecipe recipe, boolean input) {
        if (recipe == null) {
            return 0;
        }
        List<net.minecraftforge.fluids.FluidStack> fluids = input ? com.gregtechceu.gtceu.api.recipe.RecipeHelper
                .getInputFluids(recipe) : com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputFluids(recipe);
        for (net.minecraftforge.fluids.FluidStack stack : fluids) {
            if (stack.getFluid() == HyperClusterFluids.KV_CACHE_THERMAL.getFluid() ||
                    stack.getFluid() == HyperClusterFluids.COMPRESSED_KV_CACHE.getFluid()) {
                return stack.getAmount();
            }
        }
        return 0;
    }

    @Override
    public Widget createUIWidget() {
        return MachineUi.multiblockPage(this, MachineUi.multiblockControls(1));
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        String uiKey = "hypercluster.machine.context_compressor.";
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(recipeLogic.isWorkingEnabled(), recipeLogic.isWorking())
                .setWorkingStatusKeys("gtceu.multiblock.idling", "gtceu.multiblock.work_paused",
                        uiKey + "working")
                .addCustom(lines -> {
                    if (!isFormed()) {
                        return;
                    }
                    int intake = currentIntakeMb();
                    int output = currentOutputMb();
                    if (intake > 0 && output > 0) {
                        lines.add(Component.translatable(uiKey + "ratio",
                                Component.literal(String.valueOf(intake)).withStyle(ChatFormatting.AQUA),
                                Component.literal(String.valueOf(output)).withStyle(ChatFormatting.AQUA))
                                .withStyle(ChatFormatting.GRAY));
                    }
                    lines.add(Component.translatable(uiKey + "cwu",
                            Component.literal(String.valueOf(KvCacheRating.COMPRESS_CWUT))
                                    .withStyle(ChatFormatting.AQUA))
                            .withStyle(ChatFormatting.GRAY));
                })
                .addWorkingStatusLine();
    }
}
