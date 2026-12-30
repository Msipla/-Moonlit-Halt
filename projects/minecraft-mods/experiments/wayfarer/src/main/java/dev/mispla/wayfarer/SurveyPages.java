package dev.mispla.wayfarer;

import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Pages carry only surveyed geometry. A ticket, invoice or screen is issued
 * with the last packet, so a partial transfer can never become a work order. */
final class SurveyPages {
    static final int BATCH=2048;
    private long ticket;
    private Map<BlockPos,BlockState> partial;

    static FriendlyByteBuf write(Assembly.Plan plan,long ticket,Consumer<FriendlyByteBuf> send){
        var cells=plan.blocks().entrySet().iterator();
        int total=plan.blocks().size();
        for(int offset=0;;offset+=BATCH){
            int remaining=total-offset;
            var buf=PacketByteBufs.create();
            if(total<=BATCH)buf.writeVarInt(total);
            else{
                buf.writeVarInt(remaining>BATCH?0:-total);
                buf.writeLong(ticket);
                buf.writeVarInt(offset);
            }
            for(int i=0;i<Math.min(BATCH,remaining);i++){
                var cell=cells.next();
                buf.writeBlockPos(cell.getKey().subtract(plan.origin()));
                buf.writeVarInt(Block.getId(cell.getValue()));
            }
            if(remaining<=BATCH)return buf;
            send.accept(buf);
        }
    }

    Map<BlockPos,BlockState> read(FriendlyByteBuf buf){
        var blocks=partial;
        partial=null;
        int n=buf.readVarInt();
        if(n>0)blocks=new LinkedHashMap<>();
        else{
            long id=buf.readLong();
            int offset=buf.readVarInt();
            if(n==0&&offset==0){
                ticket=id;
                blocks=new LinkedHashMap<>();
            }else if(blocks==null||id!=ticket||offset!=blocks.size())return null;
            if(n<0){
                if(n==Integer.MIN_VALUE)return null;
                n=-n-offset;
                if(n<=0)return null;
            }
        }
        int count=n==0?BATCH:n;
        if(count>BATCH||count>buf.readableBytes()/9)return null;
        for(int j=0;j<count;j++){
            var pos=buf.readBlockPos();
            var state=Block.stateById(buf.readVarInt());
            if(!Loft.fits(pos)||state.isAir()||blocks.put(pos,state)!=null)return null;
        }
        if(n!=0)return blocks;
        if(!buf.isReadable())partial=blocks;
        return null;
    }
}
