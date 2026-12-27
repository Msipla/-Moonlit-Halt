package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** A temporary, depth-tested outline. No preview blocks or placement packets. */
final class LaunchPreview {
    private static Hull.Blueprint plan;
    private static Hull.Site site;
    private static BlockPos anchor;
    private static int options = -1, refresh;

    static void update(Minecraft mc) {
        var p = mc.player;
        if (p == null || mc.level == null || mc.screen != null || Cockpit.ticks > 0 || p.isSpectator()
                || !p.isShiftKeyDown() || !p.getMainHandItem().is(Wayfarer.KIT)
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || VSGameUtilsKt.isBlockInShipyard(mc.level, hit.getBlockPos())
                || mc.level.getBlockState(hit.getBlockPos()).is(Wayfarer.HELM)) {
            site = null;
            return;
        }
        int selected = Design.settings(p.getMainHandItem());
        if (selected != options) {
            plan = Hull.build(selected);
            options = selected;
            site = null;
        }
        if (site != null && anchor.equals(hit.getBlockPos()) && --refresh > 0) return;
        anchor = hit.getBlockPos().immutable();
        site = Hull.survey(mc.level, anchor, p, Design.from(options % 3), plan);
        refresh = 5;
    }

    static boolean hint(GuiGraphics g, Font font) {
        if (site == null) return false;
        int cx = g.guiWidth()/2;
        g.fill(cx-131, 6, cx+131, 36, 0xdd0c191d);
        String title = Design.from(options % 3).title + "    " + plan.size() + "    向北展开";
        g.drawCenteredString(font, title, cx, 10, Instruments.IVORY);
        String line = site.clear() ? "预计可放置  ·  南端登舱  ·  右击直接展开" : site.reason();
        g.drawCenteredString(font, Instruments.fit(font, line, 250), cx, 23,
            site.clear() ? Instruments.FOAM : Instruments.ALERT);
        return true;
    }

    static void render(WorldRenderContext ctx) {
        if (site == null || ctx.consumers() == null) return;
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.options.renderDebug || mc.screen != null || mc.level != ctx.world()) return;
        float pulse = .74f + .2f * (float)Math.sin((ctx.world().getGameTime()%80 + ctx.tickDelta()) * Math.PI / 10);
        outline(ctx.matrixStack(), ctx.consumers().getBuffer(RenderType.lines()), ctx.camera().getPosition(), anchor, site, pulse);
    }

    static void outline(PoseStack pose, VertexConsumer out, Vec3 eye, BlockPos anchor, Hull.Site site, float pulse) {
        pose.pushPose();
        pose.translate(anchor.getX()-eye.x, anchor.getY()-eye.y, anchor.getZ()-eye.z);
        var box = site.area().move(-anchor.getX(), -anchor.getY(), -anchor.getZ());
        if (site.clear()) LevelRenderer.renderLineBox(pose, out, box, .41f, .95f, .82f, pulse);
        else LevelRenderer.renderLineBox(pose, out, box, 1, .51f, .32f, .72f);
        // Mark the boarding end and the keel. Coordinates stay local at far world borders.
        var sill = new AABB(-.5,box.minY+.04,box.maxZ-.06,1.5,box.minY+.20,box.maxZ+.06);
        LevelRenderer.renderLineBox(pose, out, sill, 1, .81f, .52f, 1);
        var keel = new AABB(site.origin().subtract(anchor));
        LevelRenderer.renderLineBox(pose, out, keel, .78f, .94f, 1, .85f);
        if (site.problem() != null) {
            var cell = new AABB(site.problem().subtract(anchor)).inflate(.018);
            LevelRenderer.renderLineBox(pose, out, cell, 1, .36f, .12f, pulse);
        }
        pose.popPose();
    }
}
