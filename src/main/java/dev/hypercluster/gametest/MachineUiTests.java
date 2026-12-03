package dev.hypercluster.gametest;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;

import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
import com.lowdragmc.lowdraglib.gui.widget.DraggableScrollableWidgetGroup;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.SwitchWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.data.HyperClusterMachines;

import java.util.Objects;

@GameTestHolder(HyperCluster.MOD_ID)
@PrefixGameTestTemplate(false)
public class MachineUiTests {

    private static final String BATCH = "hypercluster_machine_ui";
    private static final int MIN_GAP = 3;

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void satelliteStationControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.API_SATELLITE_STATION);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        // 0.6.8: three credential-rack slots + the Token card slot, two labels, and six text
        // buttons (deposit, withdraw, tier, model, the distillation switch and the active
        // credential line) around the one batch toggle.
        helper.assertTrue(controls.getWidgetsByType(SlotWidget.class).size() == 4,
                "station needs the three credential-rack slots and the Token card slot");
        helper.assertTrue(controls.getWidgetsByType(ImageWidget.class).size() == 2, "station needs two slot labels");
        helper.assertTrue(controls.getWidgetsByType(ButtonWidget.class).size() == 6,
                "station needs six text buttons (deposit/withdraw/tier/model/distill/active credential)");
        helper.assertTrue(controls.getWidgetsByType(SwitchWidget.class).size() == 1, "station needs a batch toggle");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void computeRackControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.AIR_COOLED_COMPUTE_RACK);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(), "controller must be status-only");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void inferenceHatchChipBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.IV_INFERENCE_HATCH);
        // 0.6.7: two labelled slots — the inference chip / LoRA and the hybrid jailbreak card —
        // above one diagnostic screen.
        helper.assertTrue(page.widgets.size() == 5,
                "hatch needs two labels, two slots and the diagnostic screen");
        Widget chipLabel = page.widgets.get(0);
        Widget jailbreakLabel = page.widgets.get(1);
        Widget chip = page.widgets.get(2);
        Widget jailbreak = page.widgets.get(3);
        helper.assertTrue(chipLabel instanceof ImageWidget && jailbreakLabel instanceof ImageWidget &&
                chip instanceof SlotWidget && jailbreak instanceof SlotWidget, "unexpected hatch controls");
        helper.assertTrue(chip.getSelfPositionY() > chipLabel.getSelfPositionY(),
                "chip slot should be below its label");
        helper.assertTrue(jailbreak.getSelfPositionY() > jailbreakLabel.getSelfPositionY(),
                "jailbreak slot should be below its label");
        helper.assertTrue(jailbreak.getSelfPositionX() > chip.getSelfPositionX(),
                "the jailbreak column sits right of the chip column");
        helper.assertTrue(chip.getSelfPositionX() >= chipLabel.getSelfPositionX() &&
                chip.getSelfPositionX() + chip.getSize().width <=
                        chipLabel.getSelfPositionX() + chipLabel.getSize().width,
                "the chip slot must stay inside its column");
        checkStatusScreen(helper, page.widgets.get(4));
        checkBounds(helper, page);
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void fallbackGatewayStatusBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.LOCAL_FALLBACK_GATEWAY);
        helper.assertTrue(page.widgets.size() == 2, "gateway needs an icon and status panel");
        Widget icon = page.widgets.get(0);
        Widget screen = page.widgets.get(1);
        helper.assertTrue(icon instanceof ImageWidget, "gateway icon should have its own bounds");
        checkStatusScreen(helper, screen);
        helper.assertTrue(screen.getSelfPositionY() > icon.getSelfPositionY(),
                "gateway status should be below its icon");
        checkCentered(helper, page, icon);
        checkCentered(helper, page, screen);
        checkBounds(helper, page);
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void liquidRackControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.LIQUID_COOLED_COMPUTE_RACK);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(), "controller must be status-only");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void tensorClusterControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.TENSOR_PRETRAINING_CLUSTER);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(), "controller must be status-only");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void offloadNodeControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.CLOUD_OFFLOAD_NODE);
        helper.assertTrue(page.widgets.size() == 3, "the offload node needs a label, a slot and a status panel");
        Widget label = page.widgets.get(0);
        Widget slot = page.widgets.get(1);
        Widget status = page.widgets.get(2);
        helper.assertTrue(label instanceof ImageWidget && slot instanceof SlotWidget,
                "unexpected offload node controls");
        checkStatusScreen(helper, status);
        checkBounds(helper, page);
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void vramRackControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.VRAM_STORAGE_RACK);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(), "controller must be status-only");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void opticalSwitchControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.OPTICAL_FABRIC_SWITCH);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(),
                "the switch has no controls: its whole state is the status display");
        helper.assertTrue(controls.getSizeHeight() > 0,
                "the switch still needs a non-degenerate controls strip");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void moeRouterControlBounds(GameTestHelper helper) {
        WidgetGroup page = openPage(helper, HyperClusterMachines.MOE_ROUTER_RACK);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.getWidgetsByType(SlotWidget.class).isEmpty(),
                "the router controller must leave hardware access to the hatch");
        helper.assertTrue(controls.getWidgetsByType(SwitchWidget.class).size() == 2,
                "the router needs the DeepThink toggle and the display toggle");
        helper.assertTrue(controls.getWidgetsByType(ButtonWidget.class).size() == 1,
                "the router needs a local model selector");
        helper.succeed();
    }

    @GameTest(template = "hc_floor", batch = BATCH)
    public static void contextCompressorControlBounds(GameTestHelper helper) {
        // 0.6.8: the compressor is a true recipe machine — its whole state is the status display.
        WidgetGroup page = openPage(helper, HyperClusterMachines.CONTEXT_COMPRESSOR);
        WidgetGroup controls = checkMultiblockPage(helper, page);
        helper.assertTrue(controls.widgets.isEmpty(), "controller must be status-only");
        helper.succeed();
    }

    private static WidgetGroup openPage(GameTestHelper helper, MachineDefinition definition) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, definition.getBlock().defaultBlockState());
        var holder = (IMachineBlockEntity) Objects.requireNonNull(helper.getBlockEntity(pos));
        return (WidgetGroup) ((IFancyUIMachine) holder.getMetaMachine()).createMainPage(null);
    }

    private static WidgetGroup checkMultiblockPage(GameTestHelper helper, WidgetGroup page) {
        helper.assertTrue(page.widgets.size() == 2, "multiblock page needs a status screen and a controls group");
        Widget screen = page.widgets.get(0);
        WidgetGroup controls = (WidgetGroup) page.widgets.get(1);
        checkStatusScreen(helper, screen);
        helper.assertTrue(screen.getSizeHeight() <= 60, "multiblock status screen must leave room for the controls");
        helper.assertTrue(controls.getSelfPositionY() > screen.getSelfPositionY(), "controls belong below the screen");
        checkBounds(helper, page);
        checkBounds(helper, controls);
        return controls;
    }

    private static void checkStatusScreen(GameTestHelper helper, Widget widget) {
        helper.assertTrue(widget instanceof DraggableScrollableWidgetGroup, "status must have a scrolling viewport");
        var screen = (DraggableScrollableWidgetGroup) widget;
        helper.assertTrue(screen.getBackgroundTexture() == GuiTextures.DISPLAY,
                "status must use the GT display texture");
        helper.assertTrue(screen.isScrollable() && screen.isUseScissor(), "status text must scroll and be clipped");
        helper.assertTrue(screen.widgets.size() == 1 && screen.widgets.get(0) instanceof ComponentPanelWidget,
                "the status screen should contain only the status text");
    }

    private static void checkCentered(GameTestHelper helper, WidgetGroup parent, Widget child) {
        helper.assertTrue(2 * child.getSelfPositionX() + child.getSizeWidth() == parent.getSizeWidth(),
                child.getClass().getSimpleName() + " should be horizontally centered");
    }

    private static void checkBounds(GameTestHelper helper, WidgetGroup parent) {
        for (int i = 0; i < parent.widgets.size(); i++) {
            Widget first = parent.widgets.get(i);
            int left = first.getSelfPositionX();
            int top = first.getSelfPositionY();
            int right = left + first.getSizeWidth();
            int bottom = top + first.getSizeHeight();
            helper.assertTrue(left >= 0 && top >= 0 && right > left && bottom > top &&
                    right <= parent.getSizeWidth() && bottom <= parent.getSizeHeight(),
                    "widget " + i + " must have nonempty bounds inside its parent");
            for (int j = i + 1; j < parent.widgets.size(); j++) {
                Widget second = parent.widgets.get(j);
                int x = second.getSelfPositionX();
                int y = second.getSelfPositionY();
                helper.assertTrue(right + MIN_GAP <= x || x + second.getSizeWidth() + MIN_GAP <= left ||
                        bottom + MIN_GAP <= y || y + second.getSizeHeight() + MIN_GAP <= top,
                        "widgets " + i + " and " + j + " must have at least " + MIN_GAP + " px clearance");
            }
        }
    }
}
