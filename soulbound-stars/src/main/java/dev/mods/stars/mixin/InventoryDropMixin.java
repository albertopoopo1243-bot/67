package dev.mods.stars.mixin;

import dev.mods.stars.Stars;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/** Hides kept items while the inventory drops, then puts them back. */
@Mixin(Inventory.class)
public abstract class InventoryDropMixin {
    @Unique private final Map<Integer, ItemStack> stars$kept = new HashMap<>();

    @Inject(method = "dropAll", at = @At("HEAD"))
    private void stars$hide(CallbackInfo ci) {
        Inventory inventory = (Inventory) (Object) this;
        stars$kept.clear();
        int starsUsed = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            boolean keep = Stars.isEnchanted(stack);
            // The limit is checked again here, so splitting a starred stack cannot cheat it.
            if (!keep && Stars.isStarred(stack) && starsUsed < Stars.MAX_STARS) {
                keep = true;
                starsUsed++;
            }
            if (keep) {
                stars$kept.put(i, stack);
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    @Inject(method = "dropAll", at = @At("TAIL"))
    private void stars$restore(CallbackInfo ci) {
        Inventory inventory = (Inventory) (Object) this;
        stars$kept.forEach(inventory::setItem);
        stars$kept.clear();
    }
}
