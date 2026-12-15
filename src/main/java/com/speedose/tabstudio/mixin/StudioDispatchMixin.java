package com.speedose.tabstudio.mixin;
import com.speedose.tabstudio.survival.StudioRuntime;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=MinecraftClient.class,priority=900)
public class StudioDispatchMixin {
    @Inject(method="tick",at=@At("RETURN"))
    private void dispatch(CallbackInfo ci){StudioRuntime.chatClicks.tick();StudioRuntime.tabStyle.flushAfterPlayerInput();}
}
