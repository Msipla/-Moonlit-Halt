package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * A strip of tiles, read from the spindle to the tip. Two seams divide it into a deck,
 * a screen and an optional return. No world coordinates or block IDs come from the editor.
 */
record WingPlan(String tiles, int deck, int rise, int turns, int pace) {
    static final int SIZE=7, MID=3, CELLS=SIZE*SIZE, BYTES=CELLS+4;
    static final int FINISHES=5;
    static final List<WingPlan> EXAMPLES=List.of(
        pattern(3,2,3, ".11111.", "1115111", "2111112", "4333334", "4333334", "2445442", ".24442."),
        pattern(7,0,0, "..222..", "..141..", ".21112.", "4115114", "2111112", ".21112.", "..242.."),
        pattern(2,4,1, ".21112.", "2115112", "4.....4", "2.....2", "4.....4", "2442442", "4225224")
    );

    private static WingPlan pattern(int deck,int rise,int turns,String... rows) {
        return new WingPlan(String.join("",rows).replace('.','0'),deck,rise,turns,21);
    }

    WingPlan {
        if (tiles.length()!=CELLS || tiles.chars().anyMatch(c->c<'0' || c>'0'+FINISHES)
                || deck<1 || deck>SIZE || rise<0 || rise>SIZE-deck || turns<0 || turns>3
                || pace<0 || pace>=64) throw new IllegalArgumentException("Invalid wing settings");
    }
    int at(int x,int row) {return tiles.charAt(row*SIZE+x)-'0';}
    int rows() {
        for (int i=CELLS-1;i>=0;i--) if (tiles.charAt(i)!='0') return i/SIZE+1;
        return 0;
    }
    int stage(int row) {return row<deck?0:row<deck+rise?1:2;}
    int start(int stage) {return stage==0?0:stage==1?deck:deck+rise;}
    int length(int stage) {return Math.max(0,Math.min(rows(),stage==2?SIZE:start(stage+1))-start(stage));}
    boolean swing(int stage) {return stage>0 && (turns & (1<<(stage-1)))!=0;}
    int speed(int stage) {return (pace>>(2*stage))&3;}
    int duration(int stage) {return length(stage)==0?0:10+speed(stage)*8+length(stage)*2;}
    int ticks() {return duration(0)+duration(1)+duration(2);}
    int begins(int stage) {return stage==0?0:duration(0)+(stage==2?duration(1):0);}
    float phase(int stage,float tick) {
        return duration(stage)==0?0:Mth.clamp((tick-begins(stage))/duration(stage),0,1);
    }
    WingPlan paint(int x,int row,int ink) {
        int at=row*SIZE+x;
        if (at(x,row)==ink) return this;
        var s=new StringBuilder(tiles);
        s.setCharAt(at,(char)('0'+ink));
        return new WingPlan(s.toString(),deck,rise,turns,pace);
    }
    WingPlan mirrored() {
        var s=new StringBuilder(CELLS);
        for(int y=0;y<SIZE;y++)for(int x=SIZE-1;x>=0;x--)s.append(at(x,y));
        return new WingPlan(s.toString(),deck,rise,turns,pace);
    }
    // Every continuous section needs a joint to the preceding strip, including during extension.
    String issue() {
        if(at(MID,0)==0)return "先涂底排中央的轴心";
        if(length(2)>0 && rise<2)return "做回檐需留两排立面";
        if(length(2)>deck)return "回檐超过甲板，缩短末端";
        for(int y=0;y<rows();y++) {
            int x=0;
            while(x<SIZE) {
                if(at(x,y)==0){x++;continue;}
                boolean linked=false;
                while(x<SIZE && at(x,y)>0) {
                    linked|=y==0 ? x==MID : at(x,y-1)>0;
                    x++;
                }
                if(!linked)return "第 "+(y+1)+" 排悬空，请接回前一排";
            }
        }
        return null;
    }
    byte[] encode() {
        byte[] b=new byte[BYTES];
        b[0]=(byte)deck;b[1]=(byte)rise;b[2]=(byte)turns;b[3]=(byte)pace;
        for(int i=0;i<CELLS;i++)b[4+i]=(byte)(tiles.charAt(i)-'0');
        return b;
    }
    static WingPlan decode(byte[] b) {
        if(b.length!=BYTES)return null;
        var s=new StringBuilder(CELLS);
        for(int i=4;i<BYTES;i++)s.append((char)('0'+b[i]));
        try {
            var p=new WingPlan(s.toString(),b[0],b[1],b[2],b[3]);
            return p.issue()==null?p:null;
        } catch(IllegalArgumentException ex) {return null;}
    }

    record Tile(int x,int row,int ink,int stage,int depth,int y) {
        BlockPos pos(BlockPos root,Direction face) {return Parlor.cell(root,face,x,depth).above(y);}
    }
    List<Tile> layout() {
        var out=new ArrayList<Tile>();
        for(int row=0;row<SIZE;row++) for(int x=0;x<SIZE;x++) if(at(x,row)>0) {
            int stage=stage(row), step=row-start(stage);
            int depth=stage==0?step+1:stage==1?deck:deck-step;
            int y=stage==0?0:stage==1?step+1:rise+1;
            out.add(new Tile(x-MID,row,at(x,row),stage,depth,y));
        }
        return List.copyOf(out);
    }

    // One byte per column carries just solid/blocked heights, never block data.
    static int column(int x,int depth){return (depth-1)*SIZE+x+MID;}
    BlockPos obstruction(byte[] mask) {
        for(var c:envelope()) {
            int bits=mask[column(c.x,c.depth)]&255;
            for(int y=c.min;y<=c.max;y++)if((bits&(1<<y))!=0)return new BlockPos(c.x,y,-c.depth);
        }
        return null;
    }
    WingPlan alternative(byte[] mask) {
        for(int joint:new int[]{1,2,3}) if((turns&joint)==joint) {
            var p=new WingPlan(tiles,deck,rise,turns^joint,pace);
            if(p.obstruction(mask)==null)return p;
        }
        return null;
    }

    // Vertical ranges swept by a column in ship-local space, including headroom and
    // the tips of rotating plates. A sliding joint never needs the extra turning space.
    record Column(int x,int depth,int min,int max) {}
    List<Column> envelope() {
        var columns=new LinkedHashMap<Integer,Column>();
        for(var tile:layout()) {
            int stage=tile.stage, step=tile.row-start(stage)+1;
            int from=stage==0 ? 1 : tile.depth;
            int to=stage==0 ? tile.depth : deck;
            int low=stage==0 ? 0 : stage==1 ? 1 : rise+1;
            int high=stage==0 ? 2 : tile.y+1;
            if (swing(stage)) {
                if(stage==1)to+=step;
                else {to++;high=Math.max(high,rise+step+1);}
            }
            for(int z=from;z<=to;z++) {
                int key=(tile.x+MID)*16+z;
                var prev=columns.get(key);
                columns.put(key,new Column(tile.x,z,prev==null?low:Math.min(low,prev.min),
                    prev==null?high:Math.max(high,prev.max)));
            }
        }
        return List.copyOf(columns.values());
    }
}
