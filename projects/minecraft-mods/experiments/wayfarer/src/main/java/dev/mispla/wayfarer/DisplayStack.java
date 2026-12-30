package dev.mispla.wayfarer;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Public display only. Inventory, crafting and disk saves always use the original. */
final class DisplayStack {
    private DisplayStack(){}
    static ItemStack of(ItemStack source) {
        if(source.isEmpty())return ItemStack.EMPTY;
        var icon=new ItemStack(source.getItem(),source.getCount());
        var data=source.getTag();
        if(data==null)return icon;
        // Signing sets title, not display.Name. The normal hover name still honors anvil
        // renaming, and a serving counter can strip either label with resetHoverName().
        if(source.hasCustomHoverName()||source.is(Items.WRITTEN_BOOK)&&!data.getString("title").isBlank())
            icon.setHoverName(Component.literal(source.getHoverName().getString(96)));
        if(source.isDamageableItem()||data.contains("Damage",Tag.TAG_INT))icon.setDamageValue(source.getDamageValue());
        if(data.contains("Potion",Tag.TAG_STRING))icon.getOrCreateTag().putString("Potion",data.getString("Potion"));
        for(var key:new String[]{"CustomPotionColor","CustomModelData"})
            if(data.contains(key,Tag.TAG_INT))icon.getOrCreateTag().putInt(key,data.getInt(key));
        var display=data.getCompound("display");
        if(display.contains("color",Tag.TAG_INT))icon.getOrCreateTagElement("display").putInt("color",display.getInt("color"));
        var trim=data.getCompound("Trim");
        if(trim.contains("material",Tag.TAG_STRING)&&trim.contains("pattern",Tag.TAG_STRING)){
            var copy=icon.getOrCreateTagElement("Trim");
            copy.putString("material",trim.getString("material"));
            copy.putString("pattern",trim.getString("pattern"));
        }
        if(source.isEnchanted())icon.getOrCreateTag().put("Enchantments",source.getEnchantmentTags().copy());
        return icon;
    }

    static NonNullList<ItemStack> of(NonNullList<ItemStack> stock) {
        var show=NonNullList.withSize(stock.size(),ItemStack.EMPTY);
        for(int i=0;i<stock.size();i++)show.set(i,of(stock.get(i)));
        return show;
    }
}
