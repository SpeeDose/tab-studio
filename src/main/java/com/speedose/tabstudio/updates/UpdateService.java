package com.speedose.tabstudio.updates;

import java.util.*;
import java.util.concurrent.Executor;
import java.util.function.*;

/** Main-thread state machine; only its source runs on the background worker. */
public final class UpdateService {
    public static final long INTERVAL=300_000L,JOIN_DELAY=3_000L;
    public record Result(UpdateRelease release,boolean modified,String etag,long waitMillis,int status){}
    @FunctionalInterface public interface Source {Result fetch(String etag)throws Exception;}
    private final String current;private final LongSupplier clock;private final Executor worker;private final Source source;
    private volatile Result completed;
    private boolean checking;private long nextCheck,joinedAt;private int failures;private String etag="";
    private Object connection;private UpdateRelease latest;
    private final Set<String> notified=new HashSet<>();
    public UpdateService(String current,LongSupplier clock,Executor worker,Source source){this.current=current;this.clock=clock;this.worker=worker;this.source=source;}
    public void tick(Object currentConnection,boolean ready,Consumer<UpdateRelease> notify){
        long now=clock.getAsLong();
        if(connection!=currentConnection){connection=currentConnection;notified.clear();joinedAt=now;}
        var result=completed;
        if(result!=null){
            completed=null;checking=false;
            if(result.status==200||result.status==304){failures=0;if(result.modified)latest=result.release;if(result.etag!=null&&!result.etag.isBlank())etag=result.etag;nextCheck=now+Math.max(INTERVAL,result.waitMillis);}
            else {failures=Math.min(4,failures+1);nextCheck=now+Math.max(result.waitMillis,Math.min(3_600_000L,INTERVAL*(1L<<failures)));}
        }
        if(connection==null||!ready||now-joinedAt<JOIN_DELAY)return;
        if(latest!=null&&latest.newerThan(current)&&notified.add(latest.version()))notify.accept(latest);
        if(!checking&&now>=nextCheck){
            checking=true;nextCheck=now+INTERVAL;
            worker.execute(()->{try{completed=source.fetch(etag);}catch(Exception e){completed=new Result(null,false,"",INTERVAL,0);}});
        }
    }
    public long nextCheckAt(){return nextCheck;}
}
