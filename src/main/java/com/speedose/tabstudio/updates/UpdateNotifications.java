package com.speedose.tabstudio.updates;

import com.speedose.tabstudio.survival.StudioRuntime;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.*;
import java.util.concurrent.Executors;

public final class UpdateNotifications {
    private UpdateNotifications(){}
    public static void init(){
        var worker=Executors.newSingleThreadExecutor(task->{var t=new Thread(task,"TAB-Studio-updates");t.setDaemon(true);return t;});
        var service=new UpdateService(StudioRuntime.VERSION,System::currentTimeMillis,worker,new GitHubReleases());
        ClientTickEvents.END_CLIENT_TICK.register(c->service.tick(c.getNetworkHandler()==null?null:c.getNetworkHandler().getConnection(),c.player!=null&&c.world!=null,release->show(c,release)));
    }
    public static Text message(UpdateRelease release,String current){
        return Text.empty().append(Text.literal("[TAB-Studio] ").withColor(0xFFD66E))
                .append(Text.literal("Доступна новая версия ").withColor(0xE2E8F0))
                .append(Text.literal(release.version()).withColor(0x7CE6A1))
                .append(Text.literal(" • у вас "+current+"  ").withColor(0x94A3B8))
                .append(Text.literal("[Открыть релиз ↗]").styled(s->s.withColor(0x74D4FF).withUnderline(true).withClickEvent(new ClickEvent.OpenUrl(release.page()))));
    }
    public static void show(MinecraftClient client,UpdateRelease release){if(client.player!=null)client.inGameHud.getChatHud().addMessage(message(release,StudioRuntime.VERSION));}
}
