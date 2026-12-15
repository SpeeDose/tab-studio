package com.speedose.tabstudio.survival;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.*;
import com.google.gson.*;
import java.nio.file.*;

/** Independent entry point and configuration. No Murder Mystery Helper classes are loaded. */
public final class StudioRuntime implements ClientModInitializer {
    public static final Logger LOG=LoggerFactory.getLogger("TAB Studio");
    public static final String VERSION=FabricLoader.getInstance().getModContainer("tab_studio").orElseThrow().getMetadata().getVersion().getFriendlyString();
    /** MMH owns F10, playback, chat filtering and command priority when installed. */
    public static final boolean ENABLED=!FabricLoader.getInstance().isModLoaded("mm_helper");
    public static final Settings config=ENABLED?Settings.load():new Settings();
    public static final TabStyleController tabStyle=new TabStyleController();
    public static final ChatClickPriority chatClicks=new ChatClickPriority();
    public static KeyBinding menuKey;
    @Override public void onInitializeClient(){
        com.speedose.tabstudio.updates.UpdateNotifications.init();
        if(!ENABLED){LOG.info("MMH detected: standalone TAB Studio is inactive; MMH owns TAB Studio and F10");return;}
        var category=KeyBinding.Category.create(Identifier.of("tab_studio","studio"));
        menuKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.tab_studio.menu",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_F10,category));
        ClientTickEvents.END_CLIENT_TICK.register(c->{while(menuKey.wasPressed()){if(c.currentScreen instanceof com.speedose.tabstudio.gui.TabStyleScreen)c.setScreen(null);else c.setScreen(new com.speedose.tabstudio.gui.TabStyleScreen(null));}tabStyle.tick();});
        ClientPlayConnectionEvents.DISCONNECT.register((handler,c)->reset());
        ClientPlayConnectionEvents.JOIN.register((handler,sender,c)->reset());
        ClientLifecycleEvents.CLIENT_STOPPING.register(c->tabStyle.checkpoint());
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message,overlay)->overlay||!tabStyle.hideFeedback(message.getString()));
    }
    public static void reset(){chatClicks.reset();tabStyle.reset();}
    public static final class Settings {
        private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
        private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("tab-studio.json");
        public int version=1;
        public TabStyle.Settings tabStyle=new TabStyle.Settings();
        static Settings load(){try{var value=Files.exists(FILE)?JSON.fromJson(Files.readString(FILE),Settings.class):new Settings();if(value==null)throw new IllegalArgumentException("Empty configuration");if(value.tabStyle==null)value.tabStyle=new TabStyle.Settings();value.tabStyle.normalize();return value;}catch(Exception e){LOG.error("Cannot read TAB Studio configuration; original file retained",e);return new Settings();}}
        public void save(){if(!ENABLED)return;try{Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,JSON.toJson(this));Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}catch(Exception e){LOG.error("Cannot save TAB Studio configuration",e);}}
    }
}
