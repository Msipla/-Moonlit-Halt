import java.io.*;
import java.util.*;
import java.util.zip.*;
import net.minecraft.nbt.*;

/** Run against the two downloaded saves, not against a player's running world. */
class CheckHarbor {
    static final String OLD="Wayfarer-Workshop/", NEW="Wayfarer-Lamplight/";
    static int before, after, changes, untouched, volume, wet;
    record Cell(int x,int y,int z) {}
    static final Map<Cell,CompoundTag> plan=new HashMap<>();
    static void template(String file) throws IOException {
        var t=NbtIo.readCompressed(new File(file));
        need(t.getList("size",Tag.TAG_INT).toString().equals("[37,19,30]"),"template size");
        need(t.getList("entities",Tag.TAG_COMPOUND).isEmpty(),"unexpected entities");
        var palette=t.getList("palette",Tag.TAG_COMPOUND);
        int nbt=0,solids=0;
        for (var tag:t.getList("blocks",Tag.TAG_COMPOUND)) {
            var b=(CompoundTag)tag;
            var p=b.getList("pos",Tag.TAG_INT);
            int x=p.getInt(0)-38,y=p.getInt(1)+65,z=p.getInt(2)-14;
            var st=palette.getCompound(b.getInt("state"));
            var id=st.getString("Name");
            need(in(x,y,z) && plan.put(new Cell(x,y,z),st)==null,"outside or duplicate");
            if (!id.equals("minecraft:air") && !id.equals("minecraft:water")) solids++;
            if (b.contains("nbt")) nbt++;
        }
        need(plan.size()==15142 && nbt==42 && solids==2785,"template entries");
    }
    static void need(boolean ok, Object problem) {
        if (!ok) throw new IllegalStateException(problem.toString());
    }
    static byte[] read(ZipFile z, String path) throws IOException {
        try (var in=z.getInputStream(Objects.requireNonNull(z.getEntry(path),path))) {
            return in.readAllBytes();
        }
    }
    static void arrival(byte[] a, byte[] b) throws IOException {
        var old=NbtIo.readCompressed(new ByteArrayInputStream(a));
        var now=NbtIo.readCompressed(new ByteArrayInputStream(b));
        var d=old.getCompound("Data");
        d.putString("LevelName","远行屋 · 归灯水榭");
        d.putLong("DayTime",11950L);
        d.putFloat("SpawnAngle",0);
        var angles=d.getCompound("Player").getList("Rotation",Tag.TAG_FLOAT);
        angles.set(0,FloatTag.valueOf(0));
        angles.set(1,FloatTag.valueOf(-6));
        need(old.equals(now),"incoming player or world data changed");
    }
    static int word(byte[] data, int i) {
        return (data[i]&255)<<24 | (data[i+1]&255)<<16 | (data[i+2]&255)<<8 | (data[i+3]&255);
    }
    static byte[] sector(byte[] file, int i) {
        int slot=word(file,4*i), offset=(slot>>>8)*4096, len=(slot&255)*4096;
        if (len==0) return new byte[0];
        need(offset>=8192 && offset+len<=file.length, i);
        return Arrays.copyOfRange(file,offset,offset+len);
    }
    static CompoundTag inflate(byte[] data) throws IOException {
        need(data[4]==2,"compression");
        var raw=new ByteArrayInputStream(data,5,word(data,0)-1);
        try (var in=new DataInputStream(new InflaterInputStream(raw))) {
            return NbtIo.read(in);
        }
    }
    static Map<Integer,CompoundTag> sections(CompoundTag c) {
        var out=new HashMap<Integer,CompoundTag>();
        for (Tag tag:c.getList("sections",Tag.TAG_COMPOUND)) {
            var s=(CompoundTag)tag;
            if (s.contains("block_states")) out.put((int)s.getByte("Y"),s.getCompound("block_states"));
        }
        return out;
    }
    static CompoundTag[] states(CompoundTag s) {
        var result=new CompoundTag[4096];
        var pal=s.getList("palette",Tag.TAG_COMPOUND);
        var bits=s.getLongArray("data");
        int width=Math.max(4,32-Integer.numberOfLeadingZeros(pal.size()-1)), stride=64/width;
        for (int i=0;i<4096;i++) {
            int id=pal.size()==1?0:(int)(bits[i/stride]>>>(width*(i%stride)))&((1<<width)-1);
            result[i]=pal.getCompound(id);
        }
        return result;
    }
    static boolean in(int x,int y,int z) {
        return x>=-38 && x<=-2 && y>=65 && y<=83 && z>=-14 && z<=15
            && (z>=-6 || Math.abs(x+20)<=3) && (y>=67 || x>=-9);
    }
    static void compare(CompoundTag a, CompoundTag b, int cx, int cz) {
        for (var c:List.of(a,b)) need(c.getInt("xPos")==cx && c.getInt("zPos")==cz, "slot");
        var old=a.getList("block_entities",Tag.TAG_COMPOUND);
        var now=b.getList("block_entities",Tag.TAG_COMPOUND);
        before+=old.size();after+=now.size();
        for (var tag:old) need(now.contains(tag),"changed old block entity "+tag);
        for (var tag:now) if (!old.contains(tag)) {
            var f=(CompoundTag)tag;
            need(in(f.getInt("x"),f.getInt("y"),f.getInt("z")),tag);
        }
        for (String name:List.of("block_ticks","fluid_ticks")) {
            var merged=b.getList(name,Tag.TAG_COMPOUND).copy();
            merged.removeIf(t->{
                var f=(CompoundTag)t;
                return in(f.getInt("x"),f.getInt("y"),f.getInt("z"));
            });
            need(merged.equals(a.getList(name,Tag.TAG_COMPOUND)),name);
        }
        for (String name:List.of("LastUpdate","InhabitedTime","PostProcessing","structures"))
            need(Objects.equals(a.get(name),b.get(name)),name);
        var aa=sections(a);var bb=sections(b);
        need(aa.keySet().equals(bb.keySet()),"missing section");
        for (int sec:aa.keySet()) {
            var lhs=states(aa.get(sec));var rhs=states(bb.get(sec));
            for (int i=0;i<4096;i++) {
                int x=cx*16+i%16, y=sec*16+i/256, z=cz*16+i/16%16;
                if(in(x,y,z)){
                    var s=plan.remove(new Cell(x,y,z));
                    if (!rhs[i].equals(s)) throw new IllegalStateException(x+" "+y+" "+z+" "+rhs[i]+" instead of "+s);
                }
                if (lhs[i].equals(rhs[i])) continue;
                String was=lhs[i].getString("Name");
                need(in(x,y,z) && (was.equals("minecraft:air")||was.equals("minecraft:water")),
                     x+" "+y+" "+z+" "+lhs[i]+" -> "+rhs[i]);
                changes++;
                if (was.equals("minecraft:water")) wet++;
            }
            volume+=4096;
        }
    }
    static void region(byte[] old,byte[] now,int rz) throws IOException {
        for (int i=0;i<1024;i++) {
            byte[] a=sector(old,i), b=sector(now,i);
            int x=i%32-32,z=rz*32+i/32;
            if (x>=-3 && x<=-1 && z>=-1 && z<=0) compare(inflate(a),inflate(b),x,z);
            else {
                need(Arrays.equals(a,b),"other chunk "+x+" "+z);
                if (a.length!=0) untouched++;
            }
        }
    }
    public static void main(String[] args) throws Exception {
        template(args[2]);
        try (ZipFile old=new ZipFile(args[0]); ZipFile now=new ZipFile(args[1])) {
            need(old.size()==29 && old.size()==now.size(),"entry count");
            for (var it=old.entries();it.hasMoreElements();) {
                String src=it.nextElement().getName();
                need(src.startsWith(OLD),src);
                String p=src.substring(OLD.length());
                byte[] a=read(old,src), b=read(now,NEW+p);
                switch (p) {
                    case "level.dat" -> arrival(a,b);
                    case "region/r.-1.-1.mca" -> region(a,b,-1);
                    case "region/r.-1.0.mca" -> region(a,b,0);
                    default -> need(Arrays.equals(a,b),p);
                }
            }
        }
        System.out.printf("unchanged chunks %d, cells checked %d, differences %d (in water %d), old block entities %d, final %d%n",
                          untouched,volume,changes,wet,before,after);
        need(plan.isEmpty() && changes==2785 && wet==136 && volume==589824 && untouched==1118 && before==15 && after==57,"wrong revision");
    }
}
