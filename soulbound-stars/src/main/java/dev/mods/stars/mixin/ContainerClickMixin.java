package dev.mods.stars.mixin;

import dev.mods.stars.Stars;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Three quick right-clicks on one of your own slots toggles its star. */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {
    @Unique private static final long STARS$WINDOW_NANOS = 700_000_000L;
    @Unique private int stars$slot = -1;
    @Unique private int stars$clicks;
    @Unique private long stars$lastClick;
    @Unique private ItemStack stars$original = ItemStack.EMPTY;

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void stars$onClick(int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (input != ContainerInput.PICKUP || button != 1 || slotId < 0 || slotId >= menu.slots.size()) {
            stars$clicks = 0;
            return;
        }
        Slot slot = menu.slots.get(slotId);
        if (!(slot.container instanceof Inventory inventory)) {
            stars$clicks = 0;
            return;
        }

        long now = System.nanoTime();
        boolean sameRun = stars$clicks > 0 && slotId == stars$slot && now - stars$lastClick < STARS$WINDOW_NANOS;
        stars$lastClick = now;

        if (!sameRun) {
            // A run can only start with an empty cursor on a filled slot.
            if (menu.getCarried().isEmpty() && slot.hasItem()) {
                stars$slot = slotId;
                stars$original = slot.getItem().copy();
                stars$clicks = 1;
            } else {
                stars$clicks = 0;
            }
            return;
        }

        if (++stars$clicks < 3) return;
        stars$clicks = 0;

        // Only undo the first two clicks if slot + cursor still add up exactly to the
        // original stack. This is what stops any item duplication.
        ItemStack inSlot = slot.getItem();
        ItemStack carried = menu.getCarried();
        if (!inSlot.isEmpty() && !ItemStack.isSameItemSameComponents(inSlot, stars$original)) return;
        if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, stars$original)) return;
        if (inSlot.getCount() + carried.getCount() != stars$original.getCount()) return;

        ci.cancel();
        ItemStack result = stars$original.copy();
        boolean add = !Stars.isStarred(result);
        boolean full = add && Stars.countStarred(inventory) >= Stars.MAX_STARS;
        if (!full) Stars.setStarred(result, add);
        menu.setCarried(ItemStack.EMPTY);
        slot.set(result);

        if (player.level().isClientSide()) {
            if (!full) player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, add ? 1.4F : 0.7F);
        } else {
            String message = full ? "You already have " + Stars.MAX_STARS + " starred items"
                    : add ? "\u2605 Starred! You will keep this when you die"
                    : "Star removed";
            player.sendOverlayMessage(Component.literal(message));
        }
    }
}
