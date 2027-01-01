package dev.mispla.wayfarer;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.util.EntityDraggingInformation;

public final class ContactAges {
    private static boolean valid(EntityDraggingInformation r,long ship,int limit) {
        return DeckMotion.recent(r.isEntityBeingDraggedByAShip(),r.getLastShipStoodOn(),ship,
                r.getTicksSinceStoodOnShip(),limit);
    }
    public static void main(String[] args) throws Exception {
        var r=new EntityDraggingInformation();
        int limit=DeckMotion.DESCENT_TICKS;
        if (valid(r,3,limit)) throw new AssertionError("before contact");
        r.setLastShipStoodOn(3L);
        int n=0;
        for (int age=0;age<=26;age++) {
            r.setTicksSinceStoodOnShip(age);
            if (valid(r,3,limit)!=(age<=6)||valid(r,4,limit)||valid(r,3,2)!=(age<=2))
                throw new AssertionError(age);
            n++;
        }
        r.setTicksSinceStoodOnShip(1);
        r.setMountedToEntity(true);
        if (r.isEntityBeingDraggedByAShip()||valid(r,3,limit)) throw new AssertionError("mounted");
        r.setMountedToEntity(false);
        r.setLastShipStoodOn(4L);
        if (valid(r,3,limit)||!valid(r,4,limit)) throw new AssertionError("changed hull");
        System.out.println("VS ages 0 through "+(n-1)+", mounted, changed hull, no contact: passed");
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var stair=Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
        try (var in=new BufferedReader(new InputStreamReader(new GZIPInputStream(
                Files.newInputStream(Path.of(args[0])))))) {
            var keys=Arrays.asList(in.readLine().split(","));
            int matched=0;
            for(String line;(line=in.readLine())!=null;) {
                var row=line.split(",",-1);
                if (!row[keys.indexOf("world")].equals("15895") ||
                        !row[keys.indexOf("event")].equals("ship_out")) continue;
                if (!row[keys.indexOf("same")].equals("true") ||
                        !row[keys.indexOf("age")].equals("5")) throw new AssertionError("receipt");
                var feet=new Vector3d();
                var contact=new Vector3d();
                for(int i=0;i<3;i++){
                    char c="xyz".charAt(i);
                    feet.setComponent(i,Double.parseDouble(row[keys.indexOf("local_"+c)]));
                    contact.setComponent(i,Double.parseDouble(row[keys.indexOf("contact_"+c)]));
                }
                r.setLastShipStoodOn(3L);
                r.setTicksSinceStoodOnShip(5);
                r.setServerRelativePlayerPosition(contact);
                if (valid(r,3,4) || !valid(r,3,limit)) throw new AssertionError("contact age");
                var cell=DeckMotion.landing(feet,r.getServerRelativePlayerPosition());
                if (cell==null||cell.getX()!=5||cell.getY()!=2||cell.getZ()!=21)
                    throw new AssertionError("other support");
                var top=new Vector3d(feet.x,cell.getY()+1,feet.z);
                var world=EmptyBlockGetter.INSTANCE;
                if (!Boarding.supported(stair,world,cell,top) ||
                        Boarding.supported(stair,world,cell,new Vector3d(top).add(0,0,.4)) ||
                        Boarding.supported(Blocks.AIR.defaultBlockState(),world,cell,top))
                    throw new AssertionError("stair profile");
                matched++;
            }
            if (matched!=1) throw new AssertionError(matched);
            System.out.println("15895 ship_out age 5: upper tread accepted, low side and air rejected");
        }
    }
}
