package dev.mispla.wayfarer;

import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The writing on a tool rest. It carries neither a stack nor the tool's private data. */
record ToolRest(Item item,String name) {
    private static final int LIMIT=96;

    private static boolean tool(Item item){
        return item.getMaxStackSize()==1&&item.getMaxDamage()>0;
    }
    private static String inscription(ItemStack stack){
        return stack.hasCustomHoverName()?stack.getHoverName().getString(LIMIT+1):null;
    }
    private static ToolRest of(Item item,String name){
        if(!tool(item)||name!=null&&(name.isBlank()||name.length()>LIMIT))return null;
        return new ToolRest(item,name);
    }
    static ToolRest mark(ItemStack stack){
        return stack.isEmpty()?null:of(stack.getItem(),inscription(stack));
    }
    boolean fits(ItemStack stack){
        return stack.is(item)&&Objects.equals(name,inscription(stack));
    }
    Component label(){
        return name==null?Component.translatable(item.getDescriptionId()):Component.literal(name);
    }
    CompoundTag save(){
        var tag=new CompoundTag();
        tag.putString("Type",BuiltInRegistries.ITEM.getKey(item).toString());
        if(name!=null)tag.putString("Name",name);
        return tag;
    }
    static ToolRest read(CompoundTag tag){
        var id=ResourceLocation.tryParse(tag.getString("Type"));
        if(id==null||tag.contains("Name")&&!tag.contains("Name",Tag.TAG_STRING))return null;
        var item=BuiltInRegistries.ITEM.get(id);
        return item==null?null:of(item,tag.contains("Name")?tag.getString("Name"):null);
    }
}
