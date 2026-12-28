package dev.mods.stars;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;

public final class Stars {
    /** How many items can be starred at once. */
    public static final int MAX_STARS = 3;
    private static final String KEY = "soulbound_star";

    public static final ResourceKey<Enchantment> SOULBOUND = ResourceKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("soulbound_stars", "soulbound"));

    public static boolean isStarred(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(KEY, false);
    }

    public static boolean isEnchanted(ItemStack stack) {
        return stack.getEnchantments().keySet().stream().anyMatch(holder -> holder.is(SOULBOUND));
    }

    public static void setStarred(ItemStack stack, boolean starred) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        if (starred) {
            tag.putBoolean(KEY, true);
        } else {
            tag.remove(KEY);
        }
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    public static int countStarred(Inventory inventory) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isStarred(inventory.getItem(i))) count++;
        }
        return count;
    }
}
