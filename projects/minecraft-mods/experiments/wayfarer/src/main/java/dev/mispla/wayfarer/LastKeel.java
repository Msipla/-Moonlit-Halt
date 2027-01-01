package dev.mispla.wayfarer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** One last known world position per captain. No live tracking or ownership queries on respawn. */
final class LastKeel extends SavedData {
    private static final String FILE="wayfarer_last_keel";
    private static final String TEXT="message.wayfarer.last_keel.";
    private static final String[] POINTS={"n","ne","e","se","s","sw","w","nw"};
    private record Fix(ResourceLocation dimension,BlockPos pos){}
    private final Map<UUID,Fix> fixes=new HashMap<>();

    static void record(ServerPlayer captain,Vector3d centre){
        var level=captain.serverLevel();
        if(!centre.isFinite()||VSGameUtilsKt.isBlockInShipyard(level,centre.x,centre.y,centre.z))return;
        var data=level.getServer().overworld().getDataStorage();
        var book=data.computeIfAbsent(LastKeel::load,LastKeel::new,FILE);
        book.mark(captain.getUUID(),level.dimension().location(),Mth.floor(centre.x),Mth.floor(centre.y),Mth.floor(centre.z));
    }

    void mark(UUID owner,ResourceLocation dimension,int x,int y,int z){
        // BlockPos.asLong has 26 X/Z bits and 12 Y bits. Do not report wrapped coordinates.
        if(x< -33554432||x>=33554432||z< -33554432||z>=33554432||y< -2048||y>=2048)return;
        var old=fixes.get(owner);
        if(old!=null&&old.dimension.equals(dimension)&&old.pos.getX()==x&&old.pos.getY()==y&&old.pos.getZ()==z)return;
        fixes.put(owner,new Fix(dimension,new BlockPos(x,y,z)));
        setDirty();
    }

    static void respawn(ServerPlayer previous,ServerPlayer player,boolean alive){
        if(alive||player.isSpectator()||!player.getUUID().equals(previous.getUUID()))return;
        var book=player.serverLevel().getServer().overworld().getDataStorage().get(LastKeel::load,FILE);
        if(book==null)return;
        var text=book.notice(player.getUUID(),player.level().dimension().location(),player.getX(),player.getZ());
        if(text!=null)player.sendSystemMessage(text);
    }

    Component notice(UUID owner,ResourceLocation here,double x,double z){
        var fix=fixes.get(owner);
        if(fix==null)return null;
        var pos=fix.pos;
        var xyz=pos.toShortString();
        if(!fix.dimension.equals(here))return Component.translatable(TEXT+"other",fix.dimension.toString(),xyz);
        double dx=pos.getX()+.5-x,dz=pos.getZ()+.5-z;
        long range=Math.round(Math.hypot(dx,dz));
        if(range<=3)return Component.translatable(TEXT+"near",xyz);
        int sector=(int)Math.round(Pilotage.azimuth(dx,dz)/45)&7;
        return Component.translatable(TEXT+"return",xyz,Component.translatable(TEXT+POINTS[sector]),range);
    }

    @Override public CompoundTag save(CompoundTag data){
        var entries=new ListTag();
        fixes.forEach((id,fix)->{
            var tag=new CompoundTag();
            tag.putUUID("Captain",id);
            tag.putString("Dimension",fix.dimension.toString());
            tag.putLong("Keel",fix.pos.asLong());
            entries.add(tag);
        });
        data.put("Fixes",entries);
        return data;
    }

    static LastKeel load(CompoundTag data){
        var book=new LastKeel();
        var entries=data.getList("Fixes",Tag.TAG_COMPOUND);
        for(int i=0;i<entries.size();i++){
            var tag=entries.getCompound(i);
            if(!tag.hasUUID("Captain")||!tag.contains("Keel",Tag.TAG_LONG))continue;
            String name=tag.getString("Dimension");
            var dimension=ResourceLocation.tryParse(name);
            if(!name.isBlank()&&dimension!=null)
                book.fixes.put(tag.getUUID("Captain"),new Fix(dimension,BlockPos.of(tag.getLong("Keel"))));
        }
        return book;
    }
}
