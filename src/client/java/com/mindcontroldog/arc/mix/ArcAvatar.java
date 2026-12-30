package com.mindcontroldog.arc.mix;

import com.mindcontroldog.arc.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(AvatarRenderer.class)
abstract class ArcAvatar {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("TAIL"))
    private void arcExtract(Avatar entity,AvatarRenderState s,float partial,CallbackInfo ci) {
        ArcClient.extract(s,entity instanceof Player player && !player.isSpectator()?Suit.view(player):0);
    }
    @Inject(method="getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;",
        at=@At("HEAD"),cancellable=true)
    private void arcHideUnderlayer(AvatarRenderState s,CallbackInfoReturnable<Identifier> result) {
        if(ArcClient.flags(s)!=0)result.setReturnValue(ArcClient.HIDDEN);
    }
    @ModifyVariable(method="submitHand",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private Identifier arcGlove(Identifier skin) {
        var p=Minecraft.getInstance().player;
        return p!=null && Suit.view(p)!=0 && !p.isSpectator() ? ArcClient.UNDER : skin;
    }
}
