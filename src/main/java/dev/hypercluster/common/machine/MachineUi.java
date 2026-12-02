package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDisplayUIMachine;

import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.ComponentPanelWidget;
import com.lowdragmc.lowdraglib.gui.widget.DraggableScrollableWidgetGroup;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class MachineUi {

    private static final int INSET = 4;
    private static final int MULTIBLOCK_WIDTH = 190;
    private static final int BODY_WIDTH = MULTIBLOCK_WIDTH - 2 * INSET;
    private static final int DISPLAY_HEIGHT = 54;
    private static final int CONTROLS_Y = INSET + DISPLAY_HEIGHT + 4;

    private MachineUi() {}

    public static WidgetGroup multiblockPage(IDisplayUIMachine machine, WidgetGroup controls) {
        WidgetGroup page = panel(MULTIBLOCK_WIDTH, CONTROLS_Y + controls.getSize().height + INSET);
        ComponentPanelWidget text = statusText(machine.self().getLevel().isClientSide, machine::addDisplayText)
                .clickHandler(machine::handleDisplayClick);
        page.addWidgets(display(INSET, INSET, BODY_WIDTH, DISPLAY_HEIGHT, machine.getScreenTexture(), text), controls);
        return page;
    }

    public static WidgetGroup multiblockControls(int height) {
        return new WidgetGroup(INSET, CONTROLS_Y, BODY_WIDTH, height);
    }

    public static WidgetGroup panel(int width, int height) {
        WidgetGroup page = new WidgetGroup(0, 0, width, height);
        page.setBackground(GuiTextures.BACKGROUND);
        return page;
    }

    public static ComponentPanelWidget statusText(boolean clientSide, Consumer<List<Component>> content) {
        return new ComponentPanelWidget(INSET, INSET, List.of()).textSupplier(clientSide ? null : content);
    }

    public static DraggableScrollableWidgetGroup display(int x, int y, int width, int height, IGuiTexture background,
                                                         ComponentPanelWidget text) {
        int scrollBarWidth = 6;
        DraggableScrollableWidgetGroup display = new DraggableScrollableWidgetGroup(x, y, width, height)
                .setBackground(background)
                .setYScrollBarWidth(scrollBarWidth)
                .setYBarStyle(GuiTextures.SLIDER_BACKGROUND_VERTICAL, GuiTextures.SLIDER_ICON)
                .setDraggable(false)
                .setScrollable(true)
                .setUseScissor(true);
        display.addWidget(text.setMaxWidthLimit(width - 2 * INSET - scrollBarWidth));
        return display;
    }

    public static ImageWidget label(int x, int y, int width, String translationKey) {
        return new ImageWidget(x, y, width, 10, new TextTexture(translationKey)
                .setWidth(width - 4)
                .setType(TextTexture.TextType.ROLL_ALWAYS)
                .setDropShadow(false)
                .setColor(0xff1d252b));
    }

    /**
     * A flat 18 px settings button whose rolling label is read live, used for per-machine options.
     *
     * <p>
     * 0.6.7 · the press callback is server-only. LDLib fires it twice — in-line on the client with
     * {@code click.isRemote} set, then again on the server through {@code handleClientAction} — so
     * without this guard a settings action would run against client-side state and be silently
     * reverted by the next sync, or crash outright when it touches server-only data.
     */
    public static ButtonWidget button(int x, int y, int width, Supplier<Component> label, String tooltipKey,
                                      Runnable action) {
        TextTexture text = new TextTexture(() -> label.get().getString())
                .setWidth(width - 6)
                .setType(TextTexture.TextType.ROLL_ALWAYS)
                .setDropShadow(false)
                .setColor(0xff1d252b);
        ButtonWidget button = new ButtonWidget(x, y, width, 18, new GuiTextureGroup(GuiTextures.BUTTON, text),
                click -> runOnServer(click, action));
        button.setHoverTooltips(Component.translatable(tooltipKey));
        return button;
    }

    /**
     * 0.6.7 · the single server-only gate every machine settings button shares.
     *
     * <p>
     * LDLib fires a press callback twice: in-line on the client with {@link ClickData#isRemote} set,
     * and again on the server through {@code handleClientAction} with {@code isRemote == false}.
     * Only the server replay may touch persisted settings or the Token ledger — a client-side write
     * is reverted by the next sync packet, and an action that reads server-only data (the cloud
     * ledger) threw a {@code ClassCastException} on the client before this guard existed.
     */
    public static void runOnServer(ClickData click, Runnable action) {
        if (!click.isRemote) {
            action.run();
        }
    }
}
