package com.httpedro.claimsnraids.compat.hex.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.httpedro.claimsnraids.Config;
import com.httpedro.claimsnraids.claim.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Cancels HexCasting's "Break Block" spell when the target chunk is protected against the caster. */
@Mixin(targets = "at.petrak.hexcasting.common.casting.actions.spells.OpBreakBlock$Spell", remap = false)
public abstract class OpBreakBlockMixin {
    @Shadow
    @Final
    private BlockPos pos;

    @Inject(
            method = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void claimsnraids$blockInClaim(CastingEnvironment env, CallbackInfo ci) {
        if (!Config.disallowBlockBreak) {
            return;
        }
        ServerPlayer caster = env.getCaster();
        UUID casterId = caster != null ? caster.getUUID() : null;
        if (ClaimProtection.isProtected(env.getWorld(), this.pos, casterId)) {
            ci.cancel();
        }
    }
}
