package com.speedose.tabstudio.survival;

import net.minecraft.client.MinecraftClient;
import java.util.*;
import java.util.regex.Pattern;

/** Saved playback is separate from editable drafts and suspended outside Survival. */
public final class TabStyleController {
    /** Implemented by the chat screen mixin, including Chat Patches subclasses. */
    public interface ChatDraft { boolean mmh$hasChatDraft(); }
    private static final class Running {
        final TabStyle.Playback saved;long next;String last="";boolean staticDone,saleHeld,resumeFull;String heldCommand="";
        Running(TabStyle.Playback saved){this.saved=saved;}
    }
    private record Ack(TabStyle.Target target,String value,boolean clear,String owner){}
    private final EnumMap<TabStyle.Target,Running> running=new EnumMap<>(TabStyle.Target.class);
    private final ArrayDeque<Ack> acknowledgements=new ArrayDeque<>();
    public final SurvivalTabContext context=new SurvivalTabContext();
    private long nextCommand,lastSave,lastTabSentNanos;private boolean sending,dirty,dispatchRequested;
    public String status="Готово. «Применить» запоминает выбранный вариант для Survival.";
    private TabStyle.Settings settings(){return StudioRuntime.config.tabStyle;}
    public boolean running(TabStyle.Target target){var r=running.get(target);return context.allowed()&&r!=null&&!r.staticDone&&!r.saleHeld;}
    public boolean active(){return running.values().stream().anyMatch(r->!r.staticDone&&!r.saleHeld)&&context.allowed();}
    public boolean isSending(){return sending;}
    private void save(){StudioRuntime.config.save();lastSave=System.currentTimeMillis();dirty=false;}
    public void checkpoint(){if(dirty)save();}
    public void stop(TabStyle.Target target){
        running.remove(target);var p=settings().playback(target);p.enabled=false;p.pendingClear=false;save();
        status="Остановлено. Автовосстановление этого поля выключено.";
    }
    public void reset(){checkpoint();running.clear();for(var t:TabStyle.Target.values())settings().playback(t).pendingClear=false;context.reset();nextCommand=0;lastTabSentNanos=0;dispatchRequested=false;}
    private String owner(){var c=MinecraftClient.getInstance();return c.player==null?"":c.player.getUuidAsString();}
    public void apply(TabStyle.Target target){
        settings().normalize();String error=TabStyle.validate(settings(),target);
        if(!error.isEmpty()){status=error;return;}
        if(owner().isEmpty()){status="Сначала подключитесь к серверу.";return;}
        var live=new TabStyle.Settings();live.prefix=settings().prefix.copy();live.suffix=settings().suffix.copy();
        for(var t:TabStyle.Target.values())if(t!=target&&settings().playback(t).enabled){if(t==TabStyle.Target.PREFIX)live.prefix=settings().playback(t).profile.copy();else live.suffix=settings().playback(t).profile.copy();}
        error=TabStyle.validate(live,target);if(!error.isEmpty()){status=error;return;}
        settings().owner=owner();var saved=settings().playback(target);saved.profile=settings().get(target).copy();saved.nextFrame=0;saved.colorOffset=0;saved.enabled=true;saved.pendingClear=false;
        running.remove(target);save();status=context.allowed()?"Запомнено и применено на Survival.":"Запомнено. Запуск после определения Survival.";
    }
    public void clear(TabStyle.Target target){
        if(owner().isEmpty()){status="Сначала подключитесь к серверу.";return;}
        settings().owner=owner();running.remove(target);var p=settings().playback(target);p.enabled=false;p.pendingClear=true;save();
        status=context.allowed()?"Очистка поставлена в очередь.":"Очистка ожидает Survival. Автовосстановление выключено.";
    }
    public void outgoing(String command){
        if(sending)return;context.navigation(command);
        var manual=Pattern.compile("(?is)^tab (prefix|suffix) (set (.*)|clear)$").matcher(command.strip());
        if(manual.matches()){
            var target=manual.group(1).equalsIgnoreCase("prefix")?TabStyle.Target.PREFIX:TabStyle.Target.SUFFIX;
            boolean clear=manual.group(2).equalsIgnoreCase("clear");String value=clear?"":TabStyle.plain(manual.group(3)).strip();
            acknowledgements.removeIf(a->a.target==target&&a.clear==clear&&a.value.equals(value));
        }
    }
    private void send(TabStyle.Target target,String command,long frame){
        long now=System.currentTimeMillis();

        boolean clear=command.endsWith(" clear");String marker=" set ";int at=command.indexOf(marker);
        String value=clear?"":TabStyle.plain(command.substring(at+marker.length())).strip();
        // Keep unique own values across world switches: lagged replies have no reliable deadline.
        acknowledgements.removeIf(a->a.target==target&&a.clear==clear&&a.value.equals(value)&&a.owner.equals(owner()));
        while(acknowledgements.size()>=4096)acknowledgements.removeFirst();
        acknowledgements.addLast(new Ack(target,value,clear,owner()));
        sending=true;try{MinecraftClient.getInstance().getNetworkHandler().sendChatCommand(command);}finally{sending=false;}
        lastTabSentNanos=System.nanoTime();nextCommand=now+150;StudioRuntime.LOG.info("TAB command target={} frame={} clear={}",target,frame,clear);
    }
    private static final Pattern SET_ACK=Pattern.compile("(?iu)^тебе установлен новый (префикс|суффикс):\\s*(.*)$");
    private static final Pattern CLEAR_ACK=Pattern.compile("(?iu)^твой (префикс|суффикс) очищен[.!]?$");
    public boolean hideFeedback(String message){

        if(acknowledgements.isEmpty())return false;
        String text=SurvivalTabContext.clean(TabStyle.plain(message)).replaceFirst("^\\[\\d{2}:\\d{2}:\\d{2}\\]\\s*","").replaceFirst("^[›»]\\s*","")
                .replaceFirst("\\s*\\([xх×]\\d+\\)\\s*$","").strip();
        var set=SET_ACK.matcher(text);var clear=CLEAR_ACK.matcher(text);boolean isClear=clear.matches();
        if(!isClear&&!set.matches())return false;
        String slot=isClear?clear.group(1):set.group(1);var target=slot.equalsIgnoreCase("префикс")?TabStyle.Target.PREFIX:TabStyle.Target.SUFFIX;
        String value=isClear?"":set.group(2).strip();
        return acknowledgements.stream().anyMatch(a->a.owner.equals(owner())&&a.target==target&&a.clear==isClear&&a.value.equals(value));
    }
    /** Finish the full-word handoff before /sell, then let the server command limiter settle once. */
    public boolean autoSellReady(){
        if(context.allowed()&&settings().owner.equals(owner()))for(var target:TabStyle.Target.values()){
            var saved=settings().playback(target);if(!saved.enabled)continue;
            var state=running.get(target);if(state!=null&&state.staticDone)continue;
            if(state==null||!state.saleHeld||!state.heldCommand.equals(state.last))return false;
        }
        long last=Math.max(lastTabSentNanos,0L);
        return last==0||System.nanoTime()-last>=1_000_000_000L;
    }
    public boolean commandQuiet(){return lastTabSentNanos==0||System.nanoTime()-lastTabSentNanos>=1_000_000_000L;}
    public void tick(){
        if(!StudioRuntime.ENABLED)return;
        context.tick();var c=MinecraftClient.getInstance();
        if(!context.allowed()||!settings().owner.equals(owner())){dispatchRequested=false;if(!running.isEmpty()){checkpoint();running.clear();}return;}
        if(dirty&&System.currentTimeMillis()-lastSave>=2000)save();
        dispatchRequested=true;
    }
    /** Run after all END_CLIENT_TICK listeners, including MacroKeyBinds. Direct player traffic is never buffered; clickable commands have a separate vanilla-handler handoff.
     * A pending animation has no post-player cooldown and does not advance while chat is open. */
    public void flushAfterPlayerInput(){
        if(!StudioRuntime.ENABLED)return;
        if(!dispatchRequested)return;
        var c=MinecraftClient.getInstance();
        if(c.player==null||c.world==null||c.getNetworkHandler()==null||!context.allowed()||!settings().owner.equals(owner())){dispatchRequested=false;return;}
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen||StudioRuntime.chatClicks.pending())return;
        if(MacroKeyBindsCompat.pendingKeyCommand()||false)return;
        dispatchRequested=false;
        long now=System.currentTimeMillis();if(now<nextCommand)return;
        for(var t:TabStyle.Target.values()){
            var saved=settings().playback(t);
            if(saved.pendingClear){
                saved.pendingClear=false;saved.enabled=false;running.remove(t);save();
                send(t,"tab "+t.command()+" clear",saved.nextFrame);return;
            }
            if(saved.enabled&&!running.containsKey(t)){
                var live=new TabStyle.Settings();live.prefix=settings().prefixPlayback.enabled?settings().prefixPlayback.profile.copy():new TabStyle.Profile();live.suffix=settings().suffixPlayback.enabled?settings().suffixPlayback.profile.copy():new TabStyle.Profile();
                if(!TabStyle.validate(live,t).isEmpty()){status="Сохранённый вариант нарушает лимит. Измените текст и примените снова.";continue;}
                running.put(t,new Running(saved));
            }
        }
        boolean selling=false;
        for(var entry:running.entrySet()){
            var state=entry.getValue();
            if(selling&&!state.saleHeld&&!state.staticDone){
                long previous=Math.max(0,state.saved.nextFrame-1),full=TabStyle.fullFrame(state.saved.profile,previous);
                state.saved.colorOffset+=TabStyle.position(state.saved.profile,previous).frame()-TabStyle.position(state.saved.profile,full).frame();
                state.saved.nextFrame=full;state.saleHeld=true;state.resumeFull=true;
                state.heldCommand=TabStyle.command(entry.getKey(),state.saved.profile,full,state.saved.colorOffset,true);dirty=true;save();
            }else if(!selling&&state.saleHeld){state.saleHeld=false;state.next=now;}
        }
        if(selling){
            for(var entry:running.entrySet()){var state=entry.getValue();if(state.saleHeld&&!state.heldCommand.equals(state.last)){
                send(entry.getKey(),state.heldCommand,state.saved.nextFrame);state.last=state.heldCommand;return;
            }}
            return;
        }
        var due=running.entrySet().stream().filter(e->!e.getValue().staticDone&&now>=e.getValue().next).min(Comparator.comparingLong(e->e.getValue().next)).orElse(null);
        if(due==null)return;var state=due.getValue();var p=state.saved.profile;long frame=state.saved.nextFrame;
        String command=TabStyle.command(due.getKey(),p,frame,state.saved.colorOffset,state.resumeFull);state.resumeFull=false;state.saved.nextFrame=frame==Long.MAX_VALUE?0:frame+1;dirty=true;state.next=now+TabStyle.interval(p,frame);
        if(!command.equals(state.last)){send(due.getKey(),command,frame);state.last=command;}
        if(!p.animated()){state.staticDone=true;save();}
    }
}
