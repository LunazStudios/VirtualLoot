package com.lunazstudios.virtualloot.integration;

import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

public interface VirtualPastureInventory {
    record CachedPokemon(Pokemon pokemon, UUID playerId) {
    }

    NonNullList<ItemStack> virtualloot$getItems();

    List<CachedPokemon> virtualloot$getCachedPokemon(long gameTime);

    void virtualloot$invalidatePokemonCache();

    boolean virtualloot$insertGenerated(ItemStack stack);

    boolean virtualloot$insertGenerated(List<ItemStack> stacks);

    List<ItemStack> virtualloot$drainItems();

    long virtualloot$getCobbreedingTime();

    void virtualloot$setCobbreedingTime(long time);

    int virtualloot$getCobbreedingRequiredTicks();

    void virtualloot$setCobbreedingRequiredTicks(int ticks);
}
