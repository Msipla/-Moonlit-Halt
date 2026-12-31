package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.joml.Vector3f;

/** Check actual pose matrices at minimum GUI size without a GPU or window. */
final class DockViewTest {
    static void check() {
        // Real block registration needs Fabric. Here test the projection at the ship's full extent.
        var low=new BlockPos(-9,0,-32);
        var high=new BlockPos(9,18,30);
        var ship=new Hull.Blueprint(Map.of(),low,high);
        var view=new DockView();
        view.turn(86,68,0);
        view.update(320);
        for(var section:ShipyardSection.values())for(var stop:section.stops){
            var p=stop.at();
            if(p.getY()>section.cut || p.getY()<low.getY() || p.getX()<low.getX() || p.getX()>high.getX()
                    || p.getZ()<low.getZ() || p.getZ()>high.getZ())throw new AssertionError("Outside cut "+stop);
            var stack=new PoseStack();
            view.apply(stack,ship,section.cut,p,178,142,2.5f);
            var pin=stack.last().pose().transformPosition(p.getX()+.5f,p.getY()+.5f,p.getZ()+.5f,new Vector3f());
            if(pin.lengthSquared()>.001f)throw new AssertionError("Off center "+stop);
        }
        inspect(new Hull.Blueprint(Map.of(), new BlockPos(-15, -3, -15), new BlockPos(15, 15, 15)));
        inspect(new Hull.Blueprint(Map.of(), new BlockPos(-2, -1, -9), new BlockPos(4, 8, 13)));
    }

    static void inspect(Hull.Blueprint shape) {
        var low = shape.low();
        var high = shape.high();
        var view = new DockView();
        int time = 0;
        for (int pitch : new int[]{-45, 19, 68, 90}) {
            for (int yaw = 0; yaw < 360; yaw += 15) {
                view.turn(yaw, pitch, time);
                for (int frame : new int[]{0, 80, 160, 320}) {
                    view.update(time + frame);
                    for (int cut : new int[]{high.getY(), 2, low.getY()}) {
                        within(view, shape, cut, 178, 153);
                        within(view, shape, cut, 428, 245);
                    }
                }
                time += 400;
            }
        }
        view.turn(0, 90, time);
        view.update(time + 320);
        for (var fault : new BlockPos[]{low, high}) {
            for (float zoom : new float[]{1, 1.25f, 1.5f, 2, 3}) {
                var stack = new PoseStack();
                view.apply(stack, shape, fault.getY(), fault, 178, 153, zoom);
                var pin = stack.last().pose().transformPosition(fault.getX()+.5f, fault.getY()+.5f, fault.getZ()+.5f, new Vector3f());
                if (Math.abs(pin.x) > 81 || Math.abs(pin.y) > 69 || (zoom >= 2 && pin.lengthSquared() > .001f))
                    throw new AssertionError("breach lost at " + zoom + " " + pin);
            }
        }
        view.turn(120, -45, time + 500);
        view.drag(10, -8);
        var held = new PoseStack();
        view.apply(held, shape, 2, null, 178, 153, 1);
        view.update(time + 900);
        var end = new PoseStack();
        view.apply(end, shape, 2, null, 178, 153, 1);
        if (!end.last().pose().equals(held.last().pose())) throw new AssertionError("drag did not interrupt turn");
    }

    private static void within(DockView view, Hull.Blueprint shape, int cut, int w, int h) {
        var pose = new PoseStack();
        view.apply(pose, shape, cut, null, w, h, 1);
        var a = shape.low();
        var b = shape.high();
        var out = new Vector3f();
        for (int x : new int[]{a.getX(), b.getX()+1})
            for (int y : new int[]{a.getY(), Math.min(cut, b.getY())+1})
                for (int z : new int[]{a.getZ(), b.getZ()+1}) {
                    pose.last().pose().transformPosition(x, y, z, out);
                    if (!out.isFinite() || Math.abs(out.x) > w*.5f-7.99f || Math.abs(out.y) > h*.5f-7.99f)
                        throw new AssertionError("clipped hull " + shape.size() + " " + out);
                }
    }
}
