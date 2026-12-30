import net.minecraft.nbt.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;

/** Restore a new copy of the harbor from its checked-in structure and the unmodified workshop. */
public class RestoreHarbor extends CheckHarbor {
    static final Map<Cell,CompoundTag> furniture=new LinkedHashMap<>();
    static int clocks=0;

    static void readObjects(String file) throws IOException {
        template(file);
        var t=NbtIo.readCompressed(new File(file));
        for(var tag:t.getList("blocks",10)){
            var b=(CompoundTag)tag;
            if(!b.contains("nbt"))continue;
            var p=b.getList("pos",3);
            var pos=new Cell(p.getInt(0)-38,p.getInt(1)+65,p.getInt(2)-14);
            var data=b.getCompound("nbt").copy();
            data.putInt("x",pos.x());data.putInt("y",pos.y());data.putInt("z",pos.z());
            need(furniture.put(pos,data)==null,"repeated furniture");
        }
        need(furniture.size()==42,"furniture count");
    }
    static byte[] level(byte[] source)throws IOException{
        var t=NbtIo.readCompressed(new ByteArrayInputStream(source));
        var data=t.getCompound("Data");
        data.putString("LevelName","远行屋 · 归灯水榭");data.putLong("DayTime",11950);
        data.putFloat("SpawnAngle",0);
        var view=data.getCompound("Player").getList("Rotation",5);
        view.set(0,FloatTag.valueOf(0));view.set(1,FloatTag.valueOf(-6));
        var out=new ByteArrayOutputStream();
        NbtIo.writeCompressed(t,out);
        return out.toByteArray();
    }
    static void pack(CompoundTag section,CompoundTag[] states) {
        var palette=new ListTag();Map<CompoundTag,Integer> index=new LinkedHashMap<>();
        for(var s:states)if(!index.containsKey(s)){index.put(s,palette.size());palette.add(s);}
        section.put("palette",palette);
        if(palette.size()==1){section.remove("data");return;}
        int width=Math.max(4,32-Integer.numberOfLeadingZeros(palette.size()-1)),stride=64/width;
        long[] bits=new long[(4096+stride-1)/stride];
        for(int i=0;i<4096;i++)bits[i/stride]|=((long)index.get(states[i]))<<(i%stride*width);
        section.putLongArray("data",bits);
    }
    static byte[] update(byte[] old,int cx,int cz)throws IOException{
        var c=inflate(old);
        need(cx==c.getInt("xPos")&&cz==c.getInt("zPos"),"wrong chunk");
        var ticks=c.getList("block_ticks",10);
        var be=c.getList("block_entities",10);
        for(var part:sections(c).entrySet()){
            int y0=part.getKey()*16;
            if(y0<64||y0>80)continue;
            var cells=states(part.getValue());
            for(int i=0;i<4096;i++){
                int x=cx*16+i%16,y=y0+i/256,z=cz*16+i/16%16;
                var pos=new Cell(x,y,z);
                var next=plan.get(pos);
                if(next==null)continue;
                var name=cells[i].getString("Name");
                need(name.equals("minecraft:air")||name.equals("minecraft:water")||next.equals(cells[i]),pos);
                cells[i]=next;
                if(furniture.containsKey(pos))be.add(furniture.get(pos).copy());
                if(next.getString("Name").equals("wayfarer:signal_gauge")){
                    // Analog sources are polled. Lecterns only need polling at a chunk boundary.
                    String face=next.getCompound("Properties").getString("facing");
                    int sx=x+(face.equals("east")?-1:face.equals("west")?1:0);
                    int sz=z+(face.equals("south")?-1:face.equals("north")?1:0);
                    var src=plan.get(new Cell(sx,y,sz));
                    need(src!=null,"gauge outside template");
                    if(src.getString("Name").equals("minecraft:lectern")&&sx>>4==cx&&sz>>4==cz)continue;
                    var t=new CompoundTag();
                    t.putString("i","wayfarer:signal_gauge");
                    t.putInt("p",0);t.putInt("t",1);
                    t.putInt("x",x);t.putInt("y",y);t.putInt("z",z);
                    ticks.add(t);clocks++;
                }
            }
            pack(part.getValue(),cells);
        }
        c.put("block_ticks",ticks);c.put("block_entities",be);
        // Let the game compute height maps and lighting from the restored blocks.
        c.remove("isLightOn");c.remove("Heightmaps");
        for(var t:c.getList("sections",10)){
            var section=(CompoundTag)t;
            section.remove("BlockLight");section.remove("SkyLight");
        }
        var bytes=new ByteArrayOutputStream();
        try(var stream=new DataOutputStream(new DeflaterOutputStream(bytes))){NbtIo.write(c,stream);}
        var out=new ByteArrayOutputStream();
        var s=new DataOutputStream(out);s.writeInt(bytes.size()+1);s.writeByte(2);s.write(bytes.toByteArray());
        return Arrays.copyOf(out.toByteArray(),4096*((out.size()+4095)/4096));
    }
    static byte[] rewrite(byte[] old,int rz)throws IOException{
        var header=Arrays.copyOf(old,8192);
        var entries=java.nio.ByteBuffer.wrap(header);
        var blocks=new ByteArrayOutputStream();
        for(int i=0;i<1024;i++){
            var data=sector(old,i);if(data.length==0)continue;
            int cx=i%32-32,cz=rz*32+i/32;
            if(cx>=-3&&cz>=-1&&cz<=0)data=update(data,cx,cz);
            int count=data.length/4096;
            need(count>0&&count<=255&&data.length==count*4096,"oversize");
            entries.putInt(i*4,((blocks.size()/4096+2)<<8)|count);blocks.write(data);
        }
        var joined=new ByteArrayOutputStream();
        joined.write(header);blocks.writeTo(joined);return joined.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        readObjects(args[2]);
        try(var old=new ZipFile(args[0]);var out=new ZipOutputStream(Files.newOutputStream(Path.of(args[1]),StandardOpenOption.CREATE_NEW))){
            out.setLevel(9);
            for(var items=old.entries();items.hasMoreElements();){
                var src=items.nextElement().getName();need(src.startsWith(OLD)&&!src.contains(".."),src);
                var p=src.substring(OLD.length());var data=read(old,src);
                var entry=new ZipEntry(NEW+p);
                entry.setTimeLocal(java.time.LocalDateTime.of(2026,12,31,0,0));out.putNextEntry(entry);
                out.write(switch(p){
                    case "level.dat" -> level(data);
                    case "region/r.-1.-1.mca" -> rewrite(data,-1);
                    case "region/r.-1.0.mca" -> rewrite(data,0);
                    default -> data;
                });
                out.closeEntry();
            }
        }
        need(clocks==8,"gauge count");
        plan.clear();CheckHarbor.main(args);
    }
}
