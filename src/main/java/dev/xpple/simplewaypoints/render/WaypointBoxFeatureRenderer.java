package dev.xpple.simplewaypoints.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.List;

public final class WaypointBoxFeatureRenderer extends RenderTypeFeatureRenderer<WaypointBoxFeatureRenderer.Submit> {
    public static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("SimpleWaypoints Waypoint Box");

    // all zero, so FogColor.a = 0 and apply_fog leaves the color unchanged
    private @Nullable GpuBuffer noFogBuffer;

    @Override
    protected void buildGroup(FeatureFrameContext context, List<Submit> submits) {
        // mirrors ShapeOutlineFeatureRenderer#buildGroup
        Vector3f normal = new Vector3f();
        // the depth test of this render type has no effect, as the see-through pass has no depth attachment
        VertexConsumer builder = this.getVertexBuilder(RenderTypes.lines());
        for (Submit submit : submits) {
            PoseStack.Pose pose = submit.pose();
            int color = submit.color();
            float width = submit.width();
            Shapes.block().forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                normal.set((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
                builder.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(color).setNormal(pose, normal).setLineWidth(width);
                builder.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(color).setNormal(pose, normal).setLineWidth(width);
            });
        }
    }

    @Override
    public void executeGroup(FeatureFrameContext context, @Nullable OitStage stage, RenderPass renderPass, int groupIndex, List<Submit> submits, boolean strictlyOrdered) {
        if (this.noFogBuffer == null) {
            this.noFogBuffer = RenderSystem.getDevice().createBuffer(() -> "SimpleWaypoints no fog", GpuBuffer.USAGE_UNIFORM, ByteBuffer.allocateDirect(FogRenderer.FOG_UBO_SIZE));
        }
        // the fog uniform is bound from this global for every draw, so swap it out while drawing the boxes
        GpuBufferSlice previousFog = RenderSystem.getShaderFog();
        RenderSystem.setShaderFog(this.noFogBuffer.slice());
        try {
            super.executeGroup(context, stage, renderPass, groupIndex, submits, strictlyOrdered);
        } finally {
            if (previousFog != null) {
                RenderSystem.setShaderFog(previousFog);
            }
        }
    }

    @Override
    public void close() {
        if (this.noFogBuffer != null) {
            this.noFogBuffer.close();
            this.noFogBuffer = null;
        }
    }

    public record Submit(PoseStack.Pose pose, int color, float width) implements TranslucentSubmit {
        @Override
        public float distanceToCameraSq() {
            return TranslucentSubmit.computeDistanceToCameraSq(this.pose.pose(), 0.5f, 0.5f, 0.5f);
        }

        @Override
        public FeatureRendererType<Submit> featureType() {
            return TYPE;
        }
    }
}
