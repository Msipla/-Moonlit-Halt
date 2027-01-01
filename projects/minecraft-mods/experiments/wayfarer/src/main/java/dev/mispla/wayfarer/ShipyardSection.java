package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Shipyard cut planes. Stops are local block coordinates on the unmodified plan. */
enum ShipyardSection {
    EXTERIOR("外观",0),
    CABIN("舱内",2),
    LIVING("生活",3,
        new Stop("舷桥",Whitecap.LANDING,"停稳后空手点桥座","回船后空手再点收桥"),
        new Stop("收货",Whitecap.FREIGHT,"右舷楼梯旁的木桶","向船中走通往餐厅"),
        new Stop("修造",new BlockPos(-5,2,16),"左舷尾梯前照配方摆","空手点竖板记样开工"),
        new Stop("备餐",Whitecap.WHEEL,"用食物点转盘边缘","初装时选递送台一侧"),
        new Stop("翻书",Whitecap.BOOK,"讲台放三页成书","翻到第二页开餐"),
        new Stop("取餐",new BlockPos(1,2,6),"等桌板放平","空手点升起的柜台"),
        new Stop("书房",new BlockPos(7,2,-5),"沿中廊朝船头走","右手边是滑出式书房"),
        new Stop("值夜",new BlockPos(4,2,-15),"穿过蓝门到驾驶室","夜里停稳空手点卧铺")),
    GARDEN("花园",8,
        new Stop("上楼",new BlockPos(4,6,17),"从船尾两侧上楼","沿扶手去露天甲板"),
        new Stop("花房",new BlockPos(0,7,5),"降下时从两侧进入","升起后走中间短梯"),
        new Stop("花箱",new BlockPos(2,7,7),"左种发光，右种甜","骨粉催熟，空手采果"),
        new Stop("茶座",new BlockPos(-2,7,-8),"穿过花园往船头走","两排茶座沿窗排开"),
        new Stop("观海",new BlockPos(0,7,-19),"穿过茶座到前甲板","空手点露天舵台"));

    record Stop(String name,BlockPos at,String first,String second){}
    final String label;
    final int cut;
    final List<Stop> stops;
    ShipyardSection(String label,int cut,Stop... stops){
        this.label=label;
        this.cut=cut;
        this.stops=List.of(stops);
    }
}
