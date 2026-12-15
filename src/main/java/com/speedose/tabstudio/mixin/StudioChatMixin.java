package com.speedose.tabstudio.mixin;
import com.speedose.tabstudio.survival.StudioRuntime;
import net.minecraft.client.gui.hud.*;
import net.minecraft.text.Text;
import net.minecraft.network.message.MessageSignatureData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ChatHud.class)
public class StudioChatMixin {
    @Inject(method="addMessage(Lnet/minecraft/text/Text;)V",at=@At("HEAD"),cancellable=true)
    private void feedback(Text message,CallbackInfo ci){if(StudioRuntime.tabStyle.hideFeedback(message.getString()))ci.cancel();}
    @Inject(method="addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",at=@At("HEAD"),cancellable=true)
    private void feedback(Text message,MessageSignatureData signature,MessageIndicator indicator,CallbackInfo ci){if(StudioRuntime.tabStyle.hideFeedback(message.getString()))ci.cancel();}
}
