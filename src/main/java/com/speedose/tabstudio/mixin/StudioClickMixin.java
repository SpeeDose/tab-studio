package com.speedose.tabstudio.mixin;
import com.speedose.tabstudio.survival.StudioRuntime;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Screen.class)
public class StudioClickMixin {
    @Shadow protected static void handleRunCommand(ClientPlayerEntity player,String command,Screen screen){throw new AssertionError();}
    @Inject(method="handleRunCommand",at=@At("HEAD"),cancellable=true)
    private static void run(ClientPlayerEntity player,String command,Screen screen,CallbackInfo ci){if(StudioRuntime.chatClicks.defer(command,()->handleRunCommand(player,command,screen)))ci.cancel();}
}
