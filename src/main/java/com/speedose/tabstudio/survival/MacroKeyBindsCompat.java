package com.speedose.tabstudio.survival;

import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.Method;
import java.util.Map;

/** Optional integration, without linking MMH to a particular MacroKeyBinds binary. */
public final class MacroKeyBindsCompat {
    private static boolean initialized, available;
    private static Method global, server, started;
    private static Class<?> simple;
    private MacroKeyBindsCompat() {}
    public static boolean pendingKeyCommand() {
        if(!initialized){
            initialized=true;
            if(!FabricLoader.getInstance().isModLoaded("macrokeybinds"))return false;
            try {
                Class<?> util=Class.forName("com.thomas7520.macrokeybinds.util.MacroUtil");
                simple=Class.forName("com.thomas7520.macrokeybinds.object.SimpleMacro");
                global=util.getMethod("getGlobalKeybindsMap");server=util.getMethod("getServerKeybinds");started=simple.getMethod("isStart");available=true;
            } catch(ReflectiveOperationException e){StudioRuntime.LOG.warn("MacroKeyBinds pending-key integration unavailable; tick ordering remains active",e);}
        }
        if(!available)return false;
        try {
            // SimpleMacro waits 50 ms between key detection and execution. Keep the pending TAB
            // frame until that action runs; repeat/delayed actions already run before our tick hook.
            for(Method source:new Method[]{global,server})for(Object macro:((Map<?,?>)source.invoke(null)).values())
                if(simple.isInstance(macro)&&(boolean)started.invoke(macro))return true;
        } catch(ReflectiveOperationException e){available=false;StudioRuntime.LOG.warn("MacroKeyBinds integration disabled after API failure",e);}
        return false;
    }
}
