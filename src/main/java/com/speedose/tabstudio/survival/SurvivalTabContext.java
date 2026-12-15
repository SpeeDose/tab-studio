package com.speedose.tabstudio.survival;

import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import java.util.*;
import java.util.regex.Pattern;

/** Fail-closed detection independent of Murder Mystery access and menus. */
public final class SurvivalTabContext {
    private static final Pattern ADMIN=Pattern.compile("(?iu)донат\\s*[:»]?\\s*админ(?:\\b|$)");
    private static final Pattern LOCAL_RANK=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])(?:модер|легенда|владелец|властелин|антигриф|герцог|король|креатив|элита)(?![\\p{L}\\p{N}_])");
    private static final Pattern MINI=Pattern.compile("(?iu)murder\\s*mystery|bed\\s*wars|sky\\s*wars|duels|дуэли|бедварс|скайварс|роль:|детектив:|лобби мини");
    private boolean allowed, fresh, blockedDestination;
    private long notBefore=System.currentTimeMillis()+1000, stableSince;
    private String previous="";
    public String evidence="Ожидание признаков Survival";
    public static String clean(String s){return s.replaceAll("§[0-9a-fk-orA-FK-OR]","").replaceAll("[\\u200B-\\u200F\\uFEFF]","").replace('\u00a0',' ').strip();}
    public static boolean matches(String host,String sidebar,String tab){
        String domain=host.toLowerCase(Locale.ROOT).split(":",2)[0];
        boolean mased=java.util.Arrays.asList(domain.split("\\.")).contains("masedworld");
        String panel=clean(sidebar);
        return mased&&!MINI.matcher(panel).find()&&(ADMIN.matcher(panel).find()
                ||panel.toLowerCase(Locale.ROOT).contains("masedworld")&&LOCAL_RANK.matcher(clean(tab)).find());
    }
    public boolean allowed(){return allowed;}
    public void evidenceUpdated(){fresh=true;}
    public void reset(){allowed=false;fresh=false;blockedDestination=false;previous="";stableSince=0;notBefore=System.currentTimeMillis()+1200;}
    public void navigation(String command){
        String root=command.strip().split("\\s+",2)[0].toLowerCase(Locale.ROOT);
        if(!root.matches("s[1-8]|mm|bw|sw|duels|hub|lobby|survival|server|servers"))return;
        allowed=false;fresh=false;stableSince=0;previous="";blockedDestination=!root.matches("s[1-8]|survival");notBefore=System.currentTimeMillis()+1200;
        evidence="Переход: /"+root;StudioRuntime.LOG.info("TAB context suspended for /{}",root);
    }
    public void tick(){
        var c=MinecraftClient.getInstance();if(c.world==null||c.player==null||c.getNetworkHandler()==null){allowed=false;return;}
        StringBuilder sidebar=new StringBuilder(),tab=new StringBuilder();
        var board=c.world.getScoreboard();var objective=board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if(objective!=null){sidebar.append(objective.getDisplayName().getString()).append('\n');
            for(var entry:board.getScoreboardEntries(objective)){
                if(entry.display()!=null)sidebar.append(entry.display().getString()).append('\n');
                var team=board.getScoreHolderTeam(entry.owner());
                sidebar.append(team==null?entry.owner():team.getPrefix().getString()+entry.owner()+team.getSuffix().getString()).append('\n');
            }
        }
        for(var player:c.getNetworkHandler().getPlayerList()){
            if(player.getDisplayName()!=null)tab.append(player.getDisplayName().getString());
            else {var team=player.getScoreboardTeam();if(team!=null)tab.append(team.getPrefix().getString());}
            tab.append('\n');
        }
        String host=c.getCurrentServerEntry()==null?"":c.getCurrentServerEntry().address;
        boolean match=matches(host,sidebar.toString(),tab.toString());
        String signature=Boolean.toString(match);long now=System.currentTimeMillis();
        if(!previous.equals(signature)){previous=signature;stableSince=now;}
        boolean next=match&&!blockedDestination&&fresh&&now>=notBefore&&now-stableSince>=300;
        if(next!=allowed){allowed=next;StudioRuntime.LOG.info("TAB context survival={} adminSidebar={} localRanks={}",allowed,ADMIN.matcher(clean(sidebar.toString())).find(),LOCAL_RANK.matcher(clean(tab.toString())).find());}
        evidence=allowed?"Survival подтверждён":blockedDestination?"Вне Survival: команды приостановлены":"Ожидание scoreboard / TAB выживания";
    }
}
