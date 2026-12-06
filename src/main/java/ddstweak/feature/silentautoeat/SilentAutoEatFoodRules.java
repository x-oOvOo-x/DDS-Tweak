package ddstweak.feature.silentautoeat;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Checks food eligibility and configured exclusions.
 * 检查食物可用性及配置排除条件。
 */
public final class SilentAutoEatFoodRules {
    private SilentAutoEatFoodRules(){}

    public static boolean isEdible(Item item){
        if(item==null)return false;
        try{return isEdible(new ItemStack(item));}
        catch(Throwable ignored){return false;}
    }

    public static boolean isEdible(ItemStack stack){
        return stack!=null&&SilentAutoEatCompat.isFood(stack);
    }

    public static boolean isAllowed(ItemStack stack,Iterable<String> blacklist){
        if(!isEdible(stack))return false;
        String id=SilentAutoEatCompat.itemId(stack);
        if(blacklist!=null)for(String blocked:blacklist)
            if(blocked!=null&&id.equals(blocked.trim()))return false;
        return true;
    }

    /** Known vanilla single-item container remainders; never accept an arbitrary replacement. */
    static boolean isSingleUseRemainder(ItemStack food,ItemStack actual){
        if(food.isEmpty()||food.getCount()!=1)return false;
        if(actual.isEmpty())return true;
        if(actual.getCount()!=1)return false;
        String id=SilentAutoEatCompat.itemId(food),remainder=SilentAutoEatCompat.itemId(actual);
        if("minecraft:bowl".equals(remainder))
            return "minecraft:mushroom_stew".equals(id)||"minecraft:rabbit_stew".equals(id)
                    ||"minecraft:beetroot_soup".equals(id)||"minecraft:suspicious_stew".equals(id);
        return "minecraft:glass_bottle".equals(remainder)&&"minecraft:honey_bottle".equals(id);
    }

    static boolean sameStackIgnoringCount(ItemStack first,ItemStack second){
        if(first==null||second==null)return false;
        if(first.isEmpty()||second.isEmpty())return first.isEmpty()&&second.isEmpty();
        ItemStack a=first.copy(),b=second.copy();
        a.setCount(1);b.setCount(1);
        return ItemStack.matches(a,b);
    }
}
