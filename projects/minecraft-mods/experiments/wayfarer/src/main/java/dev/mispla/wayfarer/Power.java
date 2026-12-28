package dev.mispla.wayfarer;

/** One snapshot per keel. The speed cap is applied before the navigator's
 * approach limit. Boost affects the pull away, never braking or vertical hold. */
record Power(int count,int flags) {
    static final int STEAM=1, SOLAR=2, SUN=4, BUILTIN=8;
    static final Power FACTORY=new Power(2,0);
    boolean steam(){return (flags&STEAM)!=0;}
    boolean solar(){return (flags&SOLAR)!=0;}
    boolean lit(){return solar() && (flags&SUN)!=0;}
    boolean quiet(int gear){return solar() && (!steam() || lit() && Math.abs(gear)>2);}
    int percent(Hull.Mode mode){
        if(count<=0)return 0;
        return count>=2 || (flags&BUILTIN)!=0 || lit() || steam() && mode!=Hull.Mode.AIR?100:75;
    }
    double thrust(int gear,Hull.Mode mode){
        return gear*mode.speed*.25*(percent(mode)*.01);
    }
    float takeoff(int gear){
        return steam() && Math.abs(gear)<=2 && gear!=0?1.38f:1;
    }
    String display(Hull.Mode mode){
        String drive=steam()?(solar()?"混动":"蒸汽"):(solar()?"日光":"常规");
        String source=!solar()?"":lit()?" · 采光":" · 备用";
        return drive+" × "+count+source+"  "+percent(mode)+"%";
    }
}
