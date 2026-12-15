package com.speedose.tabstudio.survival;

import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;

/** Retains vanilla click handling, including validation, while handing off the TAB command channel. */
public final class ChatClickPriority {
    private record Pending(String command,Runnable vanilla,Object connection,Object world){}
    private final ArrayDeque<Pending> pending=new ArrayDeque<>();private boolean replaying;
    public boolean defer(String command,Runnable vanilla){
        if(replaying)return false;
        if(pending.isEmpty()&&StudioRuntime.tabStyle.commandQuiet())return false;
        var c=MinecraftClient.getInstance();
        if(pending.stream().noneMatch(p->p.command.equals(command)))pending.addLast(new Pending(command,vanilla,c.getNetworkHandler(),c.world));
        return true;
    }
    public boolean pending(){return !pending.isEmpty();}
    public void tick(){
        var c=MinecraftClient.getInstance();pending.removeIf(p->p.connection!=c.getNetworkHandler()||p.world!=c.world);
        if(pending.isEmpty()||!StudioRuntime.tabStyle.commandQuiet())return;
        var p=pending.removeFirst();replaying=true;try{p.vanilla.run();}finally{replaying=false;}
    }
    public void reset(){pending.clear();}
}
