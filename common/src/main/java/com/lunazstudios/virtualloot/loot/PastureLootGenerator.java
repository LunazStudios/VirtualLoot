package com.lunazstudios.virtualloot.loot;

import com.cobblemon.mod.common.api.drop.DropEntry;
import com.cobblemon.mod.common.api.drop.DropTable;
import com.cobblemon.mod.common.api.drop.ItemDropEntry;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.JsonElement;
import com.lunazstudios.virtualloot.VirtualLoot;
import com.lunazstudios.virtualloot.config.PastureLootConfig;
import com.lunazstudios.virtualloot.integration.VirtualPastureInventory;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.List;

public final class PastureLootGenerator {
    // Cobblemon 1.7.3 returns a DataComponentMap; 1.8 returns registry-dependent JSON.
    private static final Method DROP_COMPONENTS = findDropComponents();

    private PastureLootGenerator() {
    }

    public static void tick(Level world, VirtualPastureInventory inventory, List<VirtualPastureInventory.CachedPokemon> cachedPokemon, int elapsedTicks) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }

        PastureLootConfig config = PastureLootConfig.get();
        for (VirtualPastureInventory.CachedPokemon cached : cachedPokemon) {
            Pokemon pokemon = cached.pokemon();
            if (pokemon == null || pokemon.isFainted()) {
                continue;
            }

            for (int tick = 0; tick < elapsedTicks; tick++) {
                if (serverLevel.random.nextDouble() < config.dropChancePerTick()) {
                    generateDrop(serverLevel, inventory, pokemon, config);
                }
            }
        }
    }

    private static void generateDrop(ServerLevel world, VirtualPastureInventory inventory, Pokemon pokemon, PastureLootConfig config) {
        DropTable dropTable = pokemon.getForm().getDrops();
        List<DropEntry> drops = dropTable.getDrops(dropTable.getAmount(), pokemon);
        if (drops.isEmpty()) {
            return;
        }

        DropEntry drop = drops.get(world.random.nextInt(drops.size()));
        if (drop instanceof ItemDropEntry itemDrop) {
            inventory.virtualloot$insertGenerated(createStack(world, itemDrop, config));
        }
    }

    private static ItemStack createStack(ServerLevel world, ItemDropEntry drop, PastureLootConfig config) {
        String itemId = drop.getItem().toString();
        if (config.isBlacklisted(itemId)) {
            return ItemStack.EMPTY;
        }

        Item item = world.registryAccess().registryOrThrow(Registries.ITEM).get(drop.getItem());
        if (item == null) {
            return ItemStack.EMPTY;
        }

        int count = config.flattenItemQuantity() ? 1 : quantity(world, drop);
        if (count <= 0) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(item, count);
        applyDropComponents(world, drop, stack);
        return stack;
    }

    private static void applyDropComponents(ServerLevel world, ItemDropEntry drop, ItemStack stack) {
        Object components;
        try {
            components = DROP_COMPONENTS.invoke(drop);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not read Cobblemon drop components", e);
        }

        if (components instanceof DataComponentMap map) {
            DataComponentPatch.Builder builder = DataComponentPatch.builder();
            map.forEach(builder::set);
            stack.applyComponentsAndValidate(builder.build());
        } else if (components instanceof JsonElement json) {
            DataComponentPatch.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, world.registryAccess()), json)
                .ifSuccess(stack::applyComponentsAndValidate)
                .ifError(error -> VirtualLoot.LOGGER.error("Invalid drop components for {}: {}", drop.getItem(), error.message()));
        }
    }

    private static Method findDropComponents() {
        try {
            return ItemDropEntry.class.getMethod("getComponents");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Missing Cobblemon drop components accessor", e);
        }
    }

    private static int quantity(ServerLevel world, ItemDropEntry drop) {
        if (drop.getQuantityRange() != null) {
            int first = drop.getQuantityRange().getFirst();
            int last = drop.getQuantityRange().getLast();
            return first + world.random.nextInt(last - first + 1);
        }
        return drop.getQuantity();
    }
}
