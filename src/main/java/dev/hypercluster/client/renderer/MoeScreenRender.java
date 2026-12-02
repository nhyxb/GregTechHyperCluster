package dev.hypercluster.client.renderer;

import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderType;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import dev.hypercluster.HyperCluster;
import dev.hypercluster.common.machine.model.MoeRouterRackMachine;
import org.joml.Matrix4f;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * 0.6.3 · the floating {@code 6×6} whale-maid display above the MoE routing rack.
 *
 * <p>
 * The rack stays a {@code 5×5×5} multiblock — this renderer adds no blocks, so the existing
 * {@code TopologyTests} and every saved world keep working untouched. The screen is a pure
 * client-side quad {@value #SCREEN_BLOCKS} blocks wide and tall, centred on the cabinet's
 * footprint and floating just above the top frame.
 *
 * <p>
 * <b>Pixel density &amp; animation.</b> Each frame is {@code 96×96}, packed vertically as
 * {@code 96×(96*N)}. Drawn across a {@code 6×6} block area at 16 texels per block that is
 * exactly one texel per pixel: the artwork reproduces 1:1. When {@code N > 1}, frames advance
 * every {@value #TICKS_PER_FRAME} game ticks in a loop; a single-frame {@code 96×96} texture
 * resolves to {@code N = 1} and draws {@code V=[0, 1]} untouched.
 *
 * <p>
 * <b>Fullbright.</b> The quad is submitted with {@link LightTexture#FULL_BRIGHT}, so the panel
 * stays readable in an unlit machine hall and at night, like a real LED wall. It is drawn with
 * {@link RenderType#entityCutoutNoCull} so it is visible from both sides and its transparent
 * margin does not paint a black box.
 *
 * <p>
 * <b>Facing.</b> The screen plane follows the controller's horizontal facing, so rotating the
 * cabinet rotates the panel with it. Only the four horizontal directions occur: the MoE rack is
 * declared {@code RotationState.NON_Y_AXIS}.
 *
 * <p>
 * <b>No Z-fighting.</b> The panel floats {@value #SCREEN_LIFT} blocks above the roof, in open
 * air, and is the only geometry in its plane — nothing is coplanar with it.
 */
public class MoeScreenRender extends DynamicRender<MoeRouterRackMachine, MoeScreenRender> {

    /** The screen texture, {@code 96×(96*N)} px vertical frame strip (1 frame when static). */
    public static final ResourceLocation TEXTURE = HyperCluster
            .id("textures/screens/whale_maid_screen_96.png");

    /** Screen width/height in blocks: 96 px / 16 px-per-block. */
    public static final int SCREEN_BLOCKS = 6;
    /** Blocks between the cabinet roof and the screen's bottom edge. */
    public static final float SCREEN_LIFT = 0.75F;
    /** Ticks held per animation frame (3 ticks = 150 ms, matching the Aseprite source). */
    public static final int TICKS_PER_FRAME = 3;

    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;
    private static final int PNG_IHDR = 0x49484452;

    private static volatile int cachedFrameCount = -1;

    public static final Codec<MoeScreenRender> CODEC = Codec.unit(MoeScreenRender::new);
    public static final DynamicRenderType<MoeRouterRackMachine, MoeScreenRender> TYPE = new DynamicRenderType<>(
            CODEC);

    @Override
    public DynamicRenderType<MoeRouterRackMachine, MoeScreenRender> getType() {
        return TYPE;
    }

    @Override
    public void render(MoeRouterRackMachine machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!machine.isScreenLit()) {
            return;
        }
        Direction front = machine.getFrontFacing();
        if (front.getAxis() == Direction.Axis.Y) {
            front = Direction.NORTH;
        }

        poseStack.pushPose();
        // Move to the controller's block centre.
        poseStack.translate(0.5, 0.5, 0.5);
        // Rotate so that the quad's local +Z points along the controller's front face and local
        // +X runs to the viewer's right when looking at that face.
        poseStack.mulPose(Axis.YP.rotationDegrees(yRotation(front)));
        // Rise above the cabinet roof, then leave SCREEN_LIFT of clearance before the panel.
        poseStack.translate(0.0, ROOF_ABOVE_CONTROLLER + SCREEN_LIFT, 0.0);

        float half = SCREEN_BLOCKS / 2.0F;
        // 0.6.5 fix: EAST and WEST land the quad's local +X on the viewer's LEFT (the rotation
        // is 90°/270°, mirroring the panel), so their texture U axis must flip to keep the
        // artwork readable. NORTH/SOUTH were already correct.
        boolean mirrored = front == Direction.EAST || front == Direction.WEST;
        float uLeft = mirrored ? 1.0F : 0.0F;
        float uRight = mirrored ? 0.0F : 1.0F;

        int frames = frameCount();
        int frameIndex = frameIndexForTick(resolveGameTime(machine), frames);
        float vTop = vTop(frameIndex, frames);
        float vBottom = vBottom(frameIndex, frames);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Centred on the cabinet: local X spans [-half, +half], Y spans [0, SCREEN_BLOCKS].
        vertex(consumer, matrix, -half, 0.0F, uLeft, vBottom);
        vertex(consumer, matrix, half, 0.0F, uRight, vBottom);
        vertex(consumer, matrix, half, SCREEN_BLOCKS, uRight, vTop);
        vertex(consumer, matrix, -half, SCREEN_BLOCKS, uLeft, vTop);
        poseStack.popPose();
    }

    /**
     * Computes the vertical frame count from a texture's pixel dimensions: {@code height / width}
     * when the image is an exact vertical stack of square frames, or {@code 1} otherwise.
     */
    public static int frameCountFromDimensions(int width, int height) {
        if (width <= 0 || height < width || height % width != 0) {
            return 1;
        }
        return height / width;
    }

    /**
     * Reads the 24-byte PNG {@code IHDR} header from {@code stream} and derives the vertical
     * frame count via {@link #frameCountFromDimensions(int, int)}.
     */
    public static int readPngFrameCount(InputStream stream) throws IOException {
        DataInputStream data = new DataInputStream(stream);
        if (data.readLong() != PNG_SIGNATURE) {
            return 1;
        }
        data.readInt(); // IHDR chunk length
        if (data.readInt() != PNG_IHDR) {
            return 1;
        }
        int width = data.readInt();
        int height = data.readInt();
        return frameCountFromDimensions(width, height);
    }

    /** Selects the active frame index {@code [0, frameCount)} for the given game tick. */
    public static int frameIndexForTick(long gameTime, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        long cycleTicks = (long) frameCount * TICKS_PER_FRAME;
        return (int) (Math.floorMod(gameTime, cycleTicks) / TICKS_PER_FRAME);
    }

    /** Top UV V coordinate for {@code frameIndex} within a {@code frameCount}-tall strip. */
    public static float vTop(int frameIndex, int frameCount) {
        if (frameCount <= 1) {
            return 0.0F;
        }
        return (float) Math.floorMod(frameIndex, frameCount) / (float) frameCount;
    }

    /** Bottom UV V coordinate for {@code frameIndex} within a {@code frameCount}-tall strip. */
    public static float vBottom(int frameIndex, int frameCount) {
        if (frameCount <= 1) {
            return 1.0F;
        }
        return (float) (Math.floorMod(frameIndex, frameCount) + 1) / (float) frameCount;
    }

    static void invalidateTextureCache() {
        cachedFrameCount = -1;
    }

    private static int frameCount() {
        int count = cachedFrameCount;
        if (count > 0) {
            return count;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            return 1;
        }
        int resolved = 1;
        try {
            Optional<Resource> resource = mc.getResourceManager().getResource(TEXTURE);
            if (resource.isPresent()) {
                try (InputStream stream = resource.get().open()) {
                    resolved = readPngFrameCount(stream);
                }
            }
        } catch (IOException e) {
            HyperCluster.LOGGER.warn("Failed to inspect MoE screen texture {}: {}", TEXTURE, e.getMessage());
        }
        cachedFrameCount = resolved;
        return resolved;
    }

    private static long resolveGameTime(MoeRouterRackMachine machine) {
        Level level = machine.getLevel();
        if (level != null) {
            return level.getGameTime();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null) {
            return mc.level.getGameTime();
        }
        return 0L;
    }

    /** Invalidates the cached frame count when client resource packs reload (e.g. F3+T). */
    @Mod.EventBusSubscriber(modid = HyperCluster.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientReloadListener {

        private ClientReloadListener() {}

        @SubscribeEvent
        public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> invalidateTextureCache());
        }
    }

    /**
     * Blocks from the controller block's centre up to the cabinet roof's top face.
     *
     * <p>
     * In the {@code 5×5×5} pattern the controller sits in the second layer ({@code y=1}, so the
     * block spans world {@code y=1..2} and its centre is {@code y=1.5}) while the roof occupies
     * {@code y=4..5}. The top face is therefore {@code 5.0 - 1.5 = 3.5} blocks above the centre.
     */
    private static final float ROOF_ABOVE_CONTROLLER = 3.5F;

    /**
     * Y rotation that maps local +Z onto {@code front}.
     *
     * <p>
     * 0.6.5 note: at 90°/270° (WEST/EAST) the rotation also mirrors the quad's local +X relative
     * to the viewer — {@link #render} compensates by flipping the texture U axis for those two
     * facings, so the artwork never shows up horizontally mirrored.
     */
    private static float yRotation(Direction front) {
        return switch (front) {
            case SOUTH -> 0.0F;
            case WEST -> 90.0F;
            case NORTH -> 180.0F;
            case EAST -> 270.0F;
            default -> 0.0F;
        };
    }

    /** Emits one corner: fullbright, no overlay, outward normal along local +Z. */
    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float u, float v) {
        consumer.vertex(matrix, x, y, 0.0F)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 0.0F, 1.0F)
                .endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(MoeRouterRackMachine machine) {
        // The panel is 6 blocks wide and floats above the controller's own chunk section, so it
        // must not be culled together with the controller block.
        return true;
    }

    @Override
    public boolean shouldRender(MoeRouterRackMachine machine, Vec3 cameraPos) {
        return machine.isFormed();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    /**
     * Covers the whole floating panel. Without this the frustum test would only know about the
     * controller block, and the screen would pop out of view when the player looks at it from
     * the side.
     */
    @Override
    public AABB getRenderBoundingBox(MoeRouterRackMachine machine) {
        BlockPos pos = machine.getPos();
        int reach = SCREEN_BLOCKS + 1;
        return new AABB(pos.getX() - reach, pos.getY() - 1, pos.getZ() - reach,
                pos.getX() + reach + 1, pos.getY() + SCREEN_BLOCKS + 8, pos.getZ() + reach + 1);
    }
}
