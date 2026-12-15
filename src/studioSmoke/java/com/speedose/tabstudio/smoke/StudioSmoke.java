package com.speedose.tabstudio.smoke;
import com.speedose.tabstudio.survival.*;
import com.speedose.tabstudio.gui.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.world.*;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.gen.*;
import net.minecraft.world.rule.GameRules;
import net.minecraft.resource.*;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.command.CommandManager;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.nio.file.*;
import java.util.*;

/** A genuine client and integrated server, without MMH on the runtime classpath. */
public final class StudioSmoke implements ClientModInitializer {
    private static final List<String> commands=Collections.synchronizedList(new ArrayList<>());
    private static long lastTab;private static int clicked;
    private String standaloneFileBefore;
    private Object mmhController;
    private com.speedose.tabstudio.updates.UpdateService updates;
    private java.util.concurrent.atomic.AtomicLong updateClock;
    private java.util.concurrent.atomic.AtomicReference<com.speedose.tabstudio.updates.UpdateRelease> updateRelease;
    private int phase,ticks,count;private boolean done;private long began=System.currentTimeMillis();
    private final StringBuilder report=new StringBuilder();private TabStyleScreen screen;
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private void pass(String message){report.append("PASS ").append(message).append('\n');}
    private void next(int value){phase=value;ticks=0;}
    private Object get(Object object,String key)throws Exception{var f=object.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(object);}
    private void set(Object object,String key,Object value)throws Exception{var f=object.getClass().getDeclaredField(key);f.setAccessible(true);f.set(object,value);}
    private void modal(int value)throws Exception{var method=TabStyleScreen.class.getDeclaredMethod("openModal",int.class);method.setAccessible(true);method.invoke(screen,value);}
    private void shot(MinecraftClient c,String name){net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),1,t->{});}
    private void serverLine(MinecraftClient c,String line){c.getServer().execute(()->c.getServer().getPlayerManager().getPlayerList().getFirst().sendMessage(Text.literal(line),false));}
    @SuppressWarnings("unchecked") private boolean chatContains(MinecraftClient c,String line)throws Exception{var chat=c.inGameHud.getChatHud();var field=chat.getClass().getDeclaredField("messages");field.setAccessible(true);return ((List<net.minecraft.client.gui.hud.ChatHudLine>)field.get(chat)).stream().anyMatch(m->m.content().getString().contains(line));}
    private static class ClickScreen extends Screen {ClickScreen(){super(Text.empty());}static void run(MinecraftClient c){handleClickEvent(new net.minecraft.text.ClickEvent.RunCommand("/plugin_click"),c,c.currentScreen);}}
    @Override public void onInitializeClient(){
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->{
            var root=CommandManager.literal("tab");
            for(String target:List.of("prefix","suffix"))root.then(CommandManager.literal(target).then(CommandManager.literal("clear").executes(ctx->{commands.add(ctx.getInput());lastTab=System.nanoTime();ctx.getSource().getPlayerOrThrow().sendMessage(Text.literal("Твой "+(target.equals("prefix")?"префикс":"суффикс")+" очищен"),false);return 1;})).then(CommandManager.literal("set").then(CommandManager.argument("text",StringArgumentType.greedyString()).executes(ctx->{commands.add(ctx.getInput());lastTab=System.nanoTime();ctx.getSource().getPlayerOrThrow().sendMessage(Text.literal("Тебе установлен новый "+(target.equals("prefix")?"префикс":"суффикс")+": "+TabStyle.plain(StringArgumentType.getString(ctx,"text"))),false);return 1;}))));
            dispatcher.register(root);
            dispatcher.register(CommandManager.literal("plugin_click").executes(ctx->{if(System.nanoTime()-lastTab<900_000_000L)return 0;clicked++;return 1;}));
            for(String destination:List.of("mm","s8"))dispatcher.register(CommandManager.literal(destination).executes(ctx->{ctx.getSource().getServer().getScoreboard().getNullableObjective("fixture").setDisplayName(Text.literal(destination.equals("s8")?"MasedWorld":"Murder Mystery"));return 1;}));
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }
    private void tick(MinecraftClient c){if(done)return;ticks++;try{
        if(System.currentTimeMillis()-began>150000)throw new AssertionError("Timeout phase "+phase);
        if(FabricLoader.getInstance().isModLoaded("mm_helper")){coinstalled(c);return;}
        switch(phase){
            case 0->{if(c.getOverlay()!=null)return;
                check(!FabricLoader.getInstance().isModLoaded("mm_helper"),"MMH absent");check(FabricLoader.getInstance().isModLoaded("macrokeybinds"),"MacroKeyBinds present");
                check(StudioRuntime.menuKey.getDefaultKey().getCode()==299,"default F10");
                check(SurvivalTabContext.matches("mc.masedworld.net","Донат: Админ","")&&!SurvivalTabContext.matches("example.com","Донат: Админ",""),"standalone domain detection");
                check(TabStyleGuide.PAGES.size()>20&&TabStyleGuide.PAGES.stream().anyMatch(p->p.description().contains("пинг")),"visual guide includes connectivity advice");
                pass("Independent runtime: MMH absent; MacroKeyBinds present; F10 binding, server scope and guide models");
                StudioRuntime.config.tabStyle=new TabStyle.Settings();c.options.pauseOnLostFocus=false;c.options.getGuiScale().setValue(1);c.onResolutionChanged();
                c.createIntegratedServerLoader().createAndStart("studio-"+System.currentTimeMillis(),new LevelInfo("TAB Studio standalone",GameMode.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES),DataConfiguration.SAFE_MODE),GeneratorOptions.createTestWorld(),WorldPresets::createTestOptions,new TitleScreen());next(1);}
            case 1->{if(c.player==null||c.world==null||c.getOverlay()!=null)return;
                var host=net.minecraft.client.network.ClientCommonNetworkHandler.class.getDeclaredField("serverInfo");host.setAccessible(true);host.set(c.getNetworkHandler(),new net.minecraft.client.network.ServerInfo("Local fixture","mc.masedworld.net",net.minecraft.client.network.ServerInfo.ServerType.OTHER));
                c.getServer().execute(()->{var board=c.getServer().getScoreboard();var obj=board.addObjective("fixture",net.minecraft.scoreboard.ScoreboardCriterion.DUMMY,Text.literal("MasedWorld"),net.minecraft.scoreboard.ScoreboardCriterion.RenderType.INTEGER,false,null);board.getOrCreateScore(net.minecraft.scoreboard.ScoreHolder.fromName("Донат: Админ"),obj).setScore(1);board.setObjectiveSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR,obj);});
                KeyBinding.onKeyPressed(InputUtil.Type.KEYSYM.createFromCode(299));next(2);}
            case 2->{if(ticks<8)return;check(c.currentScreen instanceof TabStyleScreen,"F10 opens studio");screen=(TabStyleScreen)c.currentScreen;
                shot(c,"studio-home.png");var edit=TabStyleScreen.class.getDeclaredMethod("editSelectedColor");edit.setAccessible(true);edit.invoke(screen);check(c.currentScreen instanceof ColorEditorScreen,"independent RGB editor");next(3);}
            case 3->{if(ticks<6)return;shot(c,"studio-color.png");var color=c.currentScreen;
                ((net.minecraft.client.gui.widget.TextFieldWidget)get(color,"hexField")).setText("#123ABC");
                int x=(int)get(color,"windowX"),y=(int)get(color,"windowY"),w=(int)get(color,"windowW"),h=(int)get(color,"windowH");
                color.mouseClicked(new net.minecraft.client.gui.Click(x+w-80,y+h-20,new net.minecraft.client.input.MouseInput(0,0)),false);
                check(StudioRuntime.config.tabStyle.suffix.colors.getFirst()==0x123ABC,"RGB Done changes studio draft");
                pass("Actual F10 opens branded studio; standalone color editor accepts HEX and Done updates the palette");modal(2);next(4);}
            case 4->{if(ticks<6)return;shot(c,"studio-guide.png");set(screen,"guideScroll",5);next(5);}
            case 5->{if(ticks<6)return;shot(c,"studio-guide-animation.png");set(screen,"guideScroll",TabStyleGuide.PAGES.size()-1);next(6);}
            case 6->{if(ticks<6)return;shot(c,"studio-guide-connectivity.png");
                var close=TabStyleScreen.class.getDeclaredMethod("closeModal");close.setAccessible(true);close.invoke(screen);
                var cfg=StudioRuntime.config.tabStyle;cfg.prefix.text="[VIP]";cfg.suffix.text="example";cfg.suffix.toggle(TabStyle.Effect.TYPEWRITER);cfg.suffix.toggle(TabStyle.Effect.FLOW);cfg.suffix.cursor=TabStyle.Cursor.PIPE;cfg.suffix.intervalMs=150;
                StudioRuntime.tabStyle.apply(TabStyle.Target.PREFIX);StudioRuntime.tabStyle.apply(TabStyle.Target.SUFFIX);c.setScreen(null);next(7);}
            case 7->{if(ticks<65)return;check(commands.stream().anyMatch(s->TabStyle.plain(s).contains("example|")),"complete animated word reaches server");check(!chatContains(c,"Тебе установлен новый"),"own server replies hidden");
                pass("Independent animation packets and server ACK suppression; guide with live examples and connectivity advice renders");
                StudioRuntime.tabStyle.stop(TabStyle.Target.SUFFIX);StudioRuntime.tabStyle.clear(TabStyle.Target.PREFIX);next(8);}
            case 8->{if(ticks<8)return;check(!StudioRuntime.config.tabStyle.prefixPlayback.enabled&&!StudioRuntime.config.tabStyle.prefixPlayback.pendingClear,"one-shot clear consumed");
                check(!Files.readString(FabricLoader.getInstance().getConfigDir().resolve("tab-studio.json")).contains("pendingClear"),"clear not saved");count=commands.size();StudioRuntime.reset();StudioRuntime.tabStyle.context.evidenceUpdated();next(9);}
            case 9->{if(ticks<145)return;check(commands.size()==count,"no repeated clear after reset");serverLine(c,"[19:40:00] › Тебе установлен новый префикс: [VIP]");next(10);}
            case 10->{if(ticks<5)return;check(!chatContains(c,"Тебе установлен новый префикс: [VIP]"),"late feedback hidden across reset");
                serverLine(c,"Тебе установлен новый суффикс: manual");next(11);}
            case 11->{if(ticks<5)return;check(chatContains(c,"суффикс: manual"),"unrelated manual reply visible");pass("One-shot clear excluded from configuration and reset; late actual server reply after >7s hidden; unrelated manual reply visible");
                var p=StudioRuntime.config.tabStyle.suffix;p.text="example";p.effects=new ArrayList<>(List.of(TabStyle.Effect.FLOW));StudioRuntime.tabStyle.apply(TabStyle.Target.SUFFIX);next(12);}
            case 12->{if(ticks<8)return;set(StudioRuntime.tabStyle,"lastTabSentNanos",System.nanoTime());c.setScreen(new ChatScreen("",false));ClickScreen.run(c);next(13);}
            case 13->{if(ticks<25)return;check(clicked==1&&!StudioRuntime.chatClicks.pending(),"clicked command executes once after TAB handoff");pass("Real plugin RunCommand click outranks TAB through a server command limiter");c.setScreen(null);c.getNetworkHandler().sendChatCommand("mm");count=commands.size();next(14);}
            case 14->{if(ticks<35)return;check(commands.size()==count,"minigame blocks TAB");c.getNetworkHandler().sendChatCommand("s8");next(15);}
            case 15->{if(ticks<40)return;check(commands.size()>count,"Survival resumes");
                pass("Minigame suspension and Survival resume; saved styles and one-shot behavior use separate tab-studio.json");
                updateClock=new java.util.concurrent.atomic.AtomicLong();updateRelease=new java.util.concurrent.atomic.AtomicReference<>(new com.speedose.tabstudio.updates.UpdateRelease("1.0.3",java.net.URI.create("https://github.com/SpeeDose/tab-studio/releases/tag/v1.0.3")));
                updates=new com.speedose.tabstudio.updates.UpdateService(StudioRuntime.VERSION,updateClock::get,Runnable::run,etag->new com.speedose.tabstudio.updates.UpdateService.Result(updateRelease.get(),true,"",300000,200));
                updates.tick(c.getNetworkHandler().getConnection(),true,r->com.speedose.tabstudio.updates.UpdateNotifications.show(c,r));next(16);}
            case 16->{if(ticks<4)return;updateClock.set(3000);for(int i=0;i<100;i++)updates.tick(c.getNetworkHandler().getConnection(),true,r->com.speedose.tabstudio.updates.UpdateNotifications.show(c,r));
                check(updateMessages(c,"1.0.3")==1,"one real chat notification for available version");
                updateRelease.set(new com.speedose.tabstudio.updates.UpdateRelease("1.0.4",java.net.URI.create("https://github.com/SpeeDose/tab-studio/releases/tag/v1.0.4")));updateClock.set(updates.nextCheckAt());
                for(int i=0;i<100;i++)updates.tick(c.getNetworkHandler().getConnection(),true,r->com.speedose.tabstudio.updates.UpdateNotifications.show(c,r));
                check(updateMessages(c,"1.0.3")==1&&updateMessages(c,"1.0.4")==1,"new release while online adds one new notification only");c.setScreen(new ChatScreen("",false));next(17);}
            case 17->{if(ticks<6)return;shot(c,"studio-update-notification.png");
                Text message=com.speedose.tabstudio.updates.UpdateNotifications.message(updateRelease.get(),StudioRuntime.VERSION);check(message.getString().startsWith("[TAB-Studio]"),"branded prefix");
                var siblings=message.getSiblings();check(siblings.getFirst().getStyle().getColor().getRgb()==0xFFD66E,"gold prefix");check(siblings.getLast().getStyle().getClickEvent() instanceof net.minecraft.text.ClickEvent.OpenUrl,"clickable release link");
                pass("Actual chat: gold [TAB-Studio] prefix, newer version and clickable release link; 100 repeated ticks show one message, next online release shows one new message");finish(c,null);}
        }
    }catch(Throwable failure){finish(c,failure);}}
    @SuppressWarnings("unchecked") private long updateMessages(MinecraftClient c,String version)throws Exception{
        var chat=c.inGameHud.getChatHud();var field=chat.getClass().getDeclaredField("messages");field.setAccessible(true);
        return ((List<net.minecraft.client.gui.hud.ChatHudLine>)field.get(chat)).stream().filter(m->m.content().getString().startsWith("[TAB-Studio]")&&m.content().getString().contains("версия "+version)).count();
    }
    private void coinstalled(MinecraftClient c)throws Exception{
        switch(phase){
            case 0->{if(c.getOverlay()!=null)return;
                check(!StudioRuntime.ENABLED&&StudioRuntime.menuKey==null,"MMH disables standalone runtime and F10 registration");
                check(!new com.speedose.tabstudio.compat.StudioMixinPlugin().shouldApplyMixin("net.minecraft.client.MinecraftClient","StudioDispatchMixin"),"standalone mixins disabled before transformation");
                Path file=FabricLoader.getInstance().getConfigDir().resolve("tab-studio.json");standaloneFileBefore=Files.exists(file)?Files.readString(file):null;
                StudioRuntime.config.save();check(Objects.equals(standaloneFileBefore,Files.exists(file)?Files.readString(file):null),"inactive standalone does not write configuration");
                pass("Both actual mods load; standalone entry point, F10, mixins and config writes yield to MMH");
                c.options.pauseOnLostFocus=false;c.options.getGuiScale().setValue(1);c.onResolutionChanged();
                c.createIntegratedServerLoader().createAndStart("coinstall-"+System.currentTimeMillis(),new LevelInfo("MMH priority fixture",GameMode.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES),DataConfiguration.SAFE_MODE),GeneratorOptions.createTestWorld(),WorldPresets::createTestOptions,new TitleScreen());next(1);}
            case 1->{if(c.player==null||c.world==null||c.getOverlay()!=null)return;
                var host=net.minecraft.client.network.ClientCommonNetworkHandler.class.getDeclaredField("serverInfo");host.setAccessible(true);host.set(c.getNetworkHandler(),new net.minecraft.client.network.ServerInfo("Local fixture","mc.masedworld.net",net.minecraft.client.network.ServerInfo.ServerType.OTHER));
                c.getServer().execute(()->{var board=c.getServer().getScoreboard();var obj=board.addObjective("fixture",net.minecraft.scoreboard.ScoreboardCriterion.DUMMY,Text.literal("MasedWorld"),net.minecraft.scoreboard.ScoreboardCriterion.RenderType.INTEGER,false,null);board.getOrCreateScore(net.minecraft.scoreboard.ScoreHolder.fromName("Донат: Админ"),obj).setScore(1);board.setObjectiveSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR,obj);});
                var cfg=StudioRuntime.config.tabStyle;cfg.owner=c.player.getUuidAsString();cfg.suffixPlayback.profile.text="STANDALONE_OFF";cfg.suffixPlayback.enabled=true;cfg.suffixPlayback.nextFrame=42;
                KeyBinding.onKeyPressed(InputUtil.Type.KEYSYM.createFromCode(299));next(2);}
            case 2->{if(ticks<8)return;
                check(c.currentScreen!=null&&c.currentScreen.getClass().getName().equals("com.speedose.mm_helper.gui.SurvivalMenuScreen"),"F10 opens MMH Survival menu");shot(c,"coinstall-mmh-menu.png");
                c.setScreen((Screen)Class.forName("com.speedose.mm_helper.gui.TabStyleScreen").getConstructor(Screen.class).newInstance((Object)null));next(3);}
            case 3->{if(ticks<8)return;shot(c,"coinstall-mmh-tab-studio.png");
                Class<?> runtime=Class.forName("com.speedose.mm_helper.survival.SurvivalRuntime");Object config=runtime.getField("config").get(null);
                Object settings=Class.forName("com.speedose.mm_helper.survival.TabStyle$Settings").getConstructor().newInstance();set(config,"tabStyle",settings);set(get(settings,"prefix"),"text","MMH_PRIMARY");
                mmhController=runtime.getField("tabStyle").get(null);
                Class<?> target=Class.forName("com.speedose.mm_helper.survival.TabStyle$Target");Object prefix=target.getEnumConstants()[0];mmhController.getClass().getMethod("apply",target).invoke(mmhController,prefix);
                c.setScreen(null);next(4);}
            case 4->{if(ticks<50)return;
                check(commands.size()==1&&TabStyle.plain(commands.getFirst()).contains("MMH_PRIMARY"),"only primary MMH controller sends a command");
                check(StudioRuntime.config.tabStyle.suffixPlayback.nextFrame==42&&!StudioRuntime.tabStyle.active(),"saved standalone animation remains frozen");
                check(!chatContains(c,"Тебе установлен новый"),"MMH retains own reply filtering");
                pass("Actual F10 opens MMH menu and MMH TAB Studio; only MMH sends /tab, saved standalone playback is frozen and ACK hidden");
                c.setScreen(new ChatScreen("",false));ClickScreen.run(c);next(5);}
            case 5->{if(ticks<8)return;check(clicked==1&&!StudioRuntime.chatClicks.pending(),"click handled once by MMH without competing standalone handler");
                Path file=FabricLoader.getInstance().getConfigDir().resolve("tab-studio.json");check(Objects.equals(standaloneFileBefore,Files.exists(file)?Files.readString(file):null),"standalone saved settings remain untouched");
                pass("Plugin click executes once through MMH; standalone config unchanged throughout coinstalled session");
                com.speedose.tabstudio.updates.UpdateNotifications.show(c,new com.speedose.tabstudio.updates.UpdateRelease("1.0.3",java.net.URI.create("https://github.com/SpeeDose/tab-studio/releases/tag/v1.0.3")));next(6);}
            case 6->{if(ticks<4)return;check(updateMessages(c,"1.0.3")==1,"standalone version notice remains visible with MMH");pass("Standalone update message remains visible with MMH while MMH keeps TAB ownership");finish(c,null);}
        }
    }
    private void finish(MinecraftClient c,Throwable failure){done=true;if(failure==null)report.append("ALL PASSED\n");else{report.append("FAIL ").append(failure).append('\n');StudioRuntime.LOG.error("Standalone smoke failed",failure);}try{Files.writeString(c.runDirectory.toPath().resolve("studio-results.txt"),report.toString());}catch(Exception e){throw new RuntimeException(e);}c.scheduleStop();}
}
