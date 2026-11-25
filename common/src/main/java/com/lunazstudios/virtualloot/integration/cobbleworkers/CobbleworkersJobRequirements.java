package com.lunazstudios.virtualloot.integration.cobbleworkers;

import accieo.cobbleworkers.job.definition.Job;
import accieo.cobbleworkers.job.definition.Requirements;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class CobbleworkersJobRequirements {
    // Newer Cobbleworkers compiles these rules into predicates that require a live PokemonEntity.
    // Keep the raw rules for virtual Pokemon and let old entries expire after a datapack reload.
    private static final Map<Job, Optional<Requirements>> BY_JOB = Collections.synchronizedMap(new WeakHashMap<>());

    private CobbleworkersJobRequirements() {
    }

    public static void remember(Job job, Requirements requirements) {
        BY_JOB.put(job, Optional.ofNullable(requirements));
    }

    static boolean matches(Job job, ServerLevel world, Pokemon pokemon, boolean hasWater) {
        Optional<Requirements> requirements = BY_JOB.get(job);
        return requirements != null
            && CobbleworkersPokemonRequirements.matches(world, pokemon, requirements.orElse(null), hasWater);
    }
}
