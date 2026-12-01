package com.lunazstudios.virtualloot.mixin.cobbleworkers;

import accieo.cobbleworkers.job.definition.Job;
import accieo.cobbleworkers.job.definition.RawJob;
import accieo.cobbleworkers.job.serialization.JobCompiler;
import com.lunazstudios.virtualloot.integration.cobbleworkers.CobbleworkersJobRequirements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = JobCompiler.class, remap = false)
public abstract class JobCompilerMixin {
    @Inject(method = "compile", at = @At("RETURN"), require = 0)
    private void virtualloot$rememberRequirements(RawJob rawJob, CallbackInfoReturnable<Job> callback) {
        Job job = callback.getReturnValue();
        if (job != null) {
            CobbleworkersJobRequirements.remember(job, rawJob.getRequirements());
        }
    }
}
