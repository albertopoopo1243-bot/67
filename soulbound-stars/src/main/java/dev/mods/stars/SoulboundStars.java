package dev.mods.stars;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.Set;

public class SoulboundStars implements ModInitializer {
    /** Chance for the book in each listed structure chest. */
    private static final float CHEST_CHANCE = 0.08F;

    private static final Set<String> CHESTS = Set.of(
            "chests/ancient_city", "chests/end_city_treasure", "chests/bastion_treasure",
            "chests/stronghold_library", "chests/woodland_mansion", "chests/desert_pyramid",
            "chests/jungle_temple", "chests/nether_bridge", "chests/simple_dungeon");

    @Override
    public void onInitialize() {
        // Items left in the dead player's inventory move over to the respawned player.
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            if (alive) return;
            var from = oldPlayer.getInventory();
            var to = newPlayer.getInventory();
            for (int i = 0; i < from.getContainerSize(); i++) {
                ItemStack stack = from.getItem(i);
                if (!stack.isEmpty() && to.getItem(i).isEmpty()
                        && (Stars.isStarred(stack) || Stars.isEnchanted(stack))) {
                    to.setItem(i, stack.copy());
                }
            }
        });

        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            boolean warden = EntityTypes.WARDEN.getDefaultLootTable().map(key::equals).orElse(false);
            boolean chest = key.identifier().getNamespace().equals("minecraft")
                    && CHESTS.contains(key.identifier().getPath());
            if (!warden && !chest) return;

            registries.lookup(Registries.ENCHANTMENT)
                    .flatMap(lookup -> lookup.get(Stars.SOULBOUND))
                    .ifPresent((Holder<Enchantment> soulbound) -> {
                        LootPool.Builder pool = LootPool.lootPool()
                                .add(LootItem.lootTableItem(Items.BOOK))
                                .apply(new SetEnchantmentsFunction.Builder()
                                        .withEnchantment(soulbound, ConstantValue.exactly(1)));
                        // The Warden always drops it; chests only sometimes.
                        if (chest) pool.when(LootItemRandomChanceCondition.randomChance(CHEST_CHANCE));
                        table.withPool(pool);
                    });
        });
    }
}
