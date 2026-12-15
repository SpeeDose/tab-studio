package com.speedose.tabstudio.mixin;
import com.speedose.tabstudio.survival.StudioRuntime;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientPlayNetworkHandler.class)
public class StudioNetworkMixin {
    @Inject(method="sendChatCommand",at=@At("HEAD"))
    private void outgoing(String command,CallbackInfo ci){StudioRuntime.tabStyle.outgoing(command);}
    @Inject(method={"onTeam","onScoreboardObjectiveUpdate","onScoreboardScoreUpdate","onScoreboardScoreReset","onScoreboardDisplay","onPlayerList"},at=@At("RETURN"))
    private void evidence(CallbackInfo ci){StudioRuntime.tabStyle.context.evidenceUpdated();}
    @Inject(method={"onGameJoin","onPlayerRespawn"},at=@At("RETURN"))
    private void reset(CallbackInfo ci){StudioRuntime.reset();}
}
