package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import static dev.mispla.wayfarer.Hull.Mode;

/** A rejected frame change. Part is keel-relative, contact is a real world cell.
 * Never send VS storage coordinates as a destination for the player. */
record Clearance(Mode target, Kind kind, BlockPos part, BlockPos contact, Component object) {
    enum Kind { TERRAIN, FITTING, PASSENGER, NEIGHBOUR, FRAME, UNLOADED, BOUNDARY, WRITE }

    Clearance {
        part=part.immutable();
        contact=contact.immutable(); // BlockPos.betweenClosed reuses a mutable cursor.
    }
    static BlockPos world(Matrix4dc transform,BlockPos mount) {
        var p=transform.transformPosition(new Vector3d(mount.getX()+.5,mount.getY()+.5,mount.getZ()+.5));
        return BlockPos.containing(p.x,p.y,p.z);
    }
    String side() {
        int x=part.getX();
        return x<0?"左舷":x>0?"右舷":"中线";
    }
    String station(){
        int x=Math.abs(part.getX()),z=part.getZ();
        if(x>=7&&target==Mode.AIR)return side()+"翼尖";
        return side()+(z>2?"后段":z< -2?"前段":"中段");
    }
    String instruction(){
        return switch(kind){
            case WRITE -> "请检查机架后重试";
            case TERRAIN -> "换处驻停或移开障碍";
            case FITTING -> "检查装在展开位置的方块";
            case PASSENGER -> "请让出活动部件周围的空间";
            case NEIGHBOUR -> "请拉开两座基地的距离";
            case FRAME -> "检查原有机件是否被替换";
            case UNLOADED -> "等待附近区块加载";
            case BOUNDARY -> "请移到世界边界以内";
        };
    }
    void write(FriendlyByteBuf b){
        b.writeEnum(target).writeEnum(kind).writeBlockPos(part).writeBlockPos(contact).writeComponent(object);
    }
    static Clearance read(FriendlyByteBuf b){
        return new Clearance(b.readEnum(Mode.class),b.readEnum(Kind.class),b.readBlockPos(),b.readBlockPos(),b.readComponent());
    }
}
