package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.world.item.ItemStack;

enum Design {
    ROVER("远行屋", "四栖房车", 2,6,Mode.LAND,8,Mode.LAND,Mode.SEA,Mode.AIR,Mode.DIVE),
    BELUGA("白鲸号", "深海科考艇", 3,8,Mode.SEA,9,Mode.SEA,Mode.DIVE),
    AURORA("极光号", "远航飞艇", 2,7,Mode.AIR,18,Mode.AIR),
    CUSTOM("自建基地","自由建造",0,0,Mode.LAND,17,Mode.values());

    static final int CONFIGURATIONS=Whitecap.ID+1; // 27 legacy combinations, followed by editable homes
    final String title, purpose;
    final int width, length, ceiling;
    final Mode start;
    final java.util.Set<Mode> modes;
    Design(String title,String purpose,int w,int l,Mode start,int ceiling,Mode...modes) {
        this.title=title;
        this.purpose=purpose;
        this.width=w;
        this.length=l;
        this.start=start;
        this.ceiling=ceiling;
        this.modes=java.util.Set.of(modes);
    }
    static Design from(int n) { return n>=0 && n<values().length?values()[n]:ROVER; }
    static int settings(ItemStack s) {
        int v=s.hasTag()?s.getTag().getInt("Blueprint"):0;
        return v>=0 && v<CONFIGURATIONS?v:0;
    }
    static Design setting(int n){return n>=Estuary.ID?CUSTOM:from(n%3);}
    static String purpose(int n){return n==Whitecap.ID?Whitecap.PURPOSE:n==Horizon.ID?Horizon.PURPOSE:n==Estuary.ID?Estuary.PURPOSE:setting(n).purpose;}
    static String title(int n){return n==Whitecap.ID?Whitecap.TITLE:n==Horizon.ID?Horizon.TITLE:n==Estuary.ID?Estuary.TITLE:setting(n).title;}
}
