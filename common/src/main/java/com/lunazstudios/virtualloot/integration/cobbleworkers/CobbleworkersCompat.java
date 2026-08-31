package com.lunazstudios.virtualloot.integration.cobbleworkers;

import accieo.cobbleworkers.job.JobRegistry;
import accieo.cobbleworkers.job.context.LootGenerationContext;
import accieo.cobbleworkers.job.definition.CompiledComponent;
import accieo.cobbleworkers.job.definition.CooldownScope;
import accieo.cobbleworkers.job.definition.Job;
import accieo.cobbleworkers.job.definition.LootGenerationComponent;
import accieo.cobbleworkers.services.PlayerCooldownService;
import accieo.cobbleworkers.services.PokemonCooldownService;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.lunazstudios.virtualloot.integration.VirtualPastureInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

public final class CobbleworkersCompat {
    private static final int RANGE = 5;
    private static final TagKey<Block> ARCHAEOLOGY_BLOCKS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("cobbleworkers", "archaeology_blocks"));
    private static final List<String> JOBS = List.of(
        "cobbleworkers:archaeologist",
        "cobbleworkers:dive_looter",
        "cobbleworkers:fishing_looter",
        "cobbleworkers:pickup_looter"
    );
    private static final Map<String, Job> JOB_CACHE = new java.util.HashMap<>();
    private static final Map<Job, List<String>> LOOT_TABLE_CACHE = new WeakHashMap<>();

    private CobbleworkersCompat() {
    }

    public static void tick(Level world, BlockPos pos, VirtualPastureInventory inventory, List<VirtualPastureInventory.CachedPokemon> cachedPokemon) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }

        Environment environment = scanEnvironment(serverLevel, pos);

        for (VirtualPastureInventory.CachedPokemon cached : cachedPokemon) {
            Pokemon pokemon = cached.pokemon();
            if (pokemon == null || pokemon.isFainted()) {
                continue;
            }

            for (String jobId : JOBS) {
                Job job = job(jobId);
                if (job == null || !environmentMatches(jobId, environment.hasWater(), environment.hasArchaeologyBlock()) || isOnCooldown(job, pokemon.getUuid(), cached.playerId(), serverLevel.getGameTime())) {
                    continue;
                }
                if (!CobbleworkersPokemonRequirements.matches(serverLevel, pokemon, job.getRequirements(), environment.hasWater())) {
                    continue;
                }

                List<ItemStack> generated = generateLoot(serverLevel, pos, job);
                if (!generated.isEmpty() && !inventory.virtualloot$insertGenerated(generated)) {
                    continue;
                }
                markCooldown(job, pokemon.getUuid(), cached.playerId(), serverLevel.getGameTime());
            }
        }
    }

    private static boolean environmentMatches(String jobId, boolean hasWater, boolean hasArchaeologyBlock) {
        return switch (jobId) {
            case "cobbleworkers:dive_looter", "cobbleworkers:fishing_looter" -> hasWater;
            case "cobbleworkers:archaeologist" -> hasArchaeologyBlock;
            default -> true;
        };
    }

    private static Environment scanEnvironment(ServerLevel world, BlockPos origin) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
        boolean hasWater = false;
        boolean hasArchaeologyBlock = false;
        for (int x = origin.getX() - RANGE; x <= origin.getX() + RANGE; x++) {
            for (int y = origin.getY() - RANGE; y <= origin.getY() + RANGE; y++) {
                for (int z = origin.getZ() - RANGE; z <= origin.getZ() + RANGE; z++) {
                    cursor.set(x, y, z);
                    above.set(x, y + 1, z);
                    if (!world.hasChunkAt(cursor) || !world.hasChunkAt(above)) {
                        continue;
                    }
                    BlockState state = world.getBlockState(cursor);
                    boolean waterCandidate = !hasWater && state.getFluidState().is(Fluids.WATER);
                    boolean archaeologyCandidate = !hasArchaeologyBlock && state.is(ARCHAEOLOGY_BLOCKS);
                    if ((waterCandidate || archaeologyCandidate) && world.getBlockState(above).isAir()) {
                        hasWater |= waterCandidate;
                        hasArchaeologyBlock |= archaeologyCandidate;
                        if (hasWater && hasArchaeologyBlock) {
                            return new Environment(true, true);
                        }
                    }
                }
            }
        }
        return new Environment(hasWater, hasArchaeologyBlock);
    }

    private static List<ItemStack> generateLoot(ServerLevel world, BlockPos pos, Job job) {
        List<String> lootTables = lootTables(job);
        if (lootTables.isEmpty()) {
            return List.of();
        }

        ResourceLocation selected = ResourceLocation.tryParse(lootTables.get(world.random.nextInt(lootTables.size())));
        if (selected == null) {
            return List.of();
        }

        LootParams params = new LootParams.Builder(world)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
            .create(LootContextParamSets.CHEST);
        LootTable table = world.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, selected));
        List<ItemStack> generated = new ArrayList<>();
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                generated.add(stack);
            }
        }
        return generated;
    }

    private static List<String> lootTables(Job job) {
        List<String> cached = LOOT_TABLE_CACHE.get(job);
        if (cached != null) {
            return cached;
        }

        List<String> lootTables = new ArrayList<>();
        for (CompiledComponent compiled : job.getComponents()) {
            if (compiled.getComponent() instanceof LootGenerationComponent loot && loot.getContext() == LootGenerationContext.STATIC_TABLE && loot.getLootTables() != null) {
                lootTables.addAll(loot.getLootTables());
            }
        }
        List<String> immutable = List.copyOf(lootTables);
        LOOT_TABLE_CACHE.put(job, immutable);
        return immutable;
    }

    private static Job job(String jobId) {
        Job cached = JOB_CACHE.get(jobId);
        if (cached != null) {
            return cached;
        }
        Job resolved = JobRegistry.INSTANCE.get(jobId);
        if (resolved != null) {
            JOB_CACHE.put(jobId, resolved);
        }
        return resolved;
    }

    private static boolean isOnCooldown(Job job, UUID pokemonId, UUID playerId, long gameTime) {
        if (job.getCooldownScope() == CooldownScope.PER_PLAYER) {
            return playerId == null || PlayerCooldownService.INSTANCE.isOnCooldown(playerId, job.getId(), gameTime);
        }
        return PokemonCooldownService.INSTANCE.isOnCooldown(pokemonId, job.getId(), gameTime);
    }

    private static void markCooldown(Job job, UUID pokemonId, UUID playerId, long gameTime) {
        long cooldownTicks = Math.max(0, job.getCooldown()) * 20L;
        if (job.getCooldownScope() == CooldownScope.PER_PLAYER) {
            if (playerId != null) {
                PlayerCooldownService.INSTANCE.markExecuted(playerId, job.getId(), gameTime, cooldownTicks);
            }
            return;
        }
        PokemonCooldownService.INSTANCE.markExecuted(pokemonId, job.getId(), gameTime, cooldownTicks);
    }

    private record Environment(boolean hasWater, boolean hasArchaeologyBlock) {
    }
}
