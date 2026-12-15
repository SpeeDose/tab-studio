package com.speedose.tabstudio.updates;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpHeaders;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** Deterministic checks plus real local HTTP; no GitHub credentials or published test releases. */
public final class UpdateChecks {
    private static final StringBuilder report=new StringBuilder();
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void pass(String value){report.append("PASS ").append(value).append('\n');}
    private static String release(String version,String minecraft,boolean draft,boolean prerelease,boolean asset){return "{\"tag_name\":\"v"+version+"\",\"draft\":"+draft+",\"prerelease\":"+prerelease+",\"html_url\":\"https://github.com/SpeeDose/tab-studio/releases/tag/v"+version+"\",\"assets\":"+(asset?"[{\"name\":\"tab-studio-fabric-mc"+minecraft+"-"+version+".jar\",\"state\":\"uploaded\"}]":"[]")+"}";}
    private static UpdateRelease version(String number){return new UpdateRelease(number,URI.create("https://github.com/SpeeDose/tab-studio/releases/tag/v"+number));}
    public static void main(String[] args)throws Exception{
        check(version("1.0.10").newerThan("1.0.2"),"numeric version sorting");check(!version("1.0.2").newerThan("1.0.2")&&!version("1.0.1").newerThan("1.0.2"),"same and old ignored");
        check(version("1.0.2").newerThan("1.0.2-beta.1")&&!version("nonsense").newerThan("1.0.2"),"stable and malformed versions");pass("Semantic versions: numeric ordering, current/older ignored, prerelease transition, malformed version rejected");
        String json="["+release("1.0.3","1.21.11",false,false,true)+","+release("1.0.10","1.21.11",false,false,true)+","+release("2.0.0","1.22",false,false,true)+","+release("1.0.11","1.21.11",true,false,true)+","+release("1.0.12-beta.1","1.21.11",false,true,true)+","+release("1.0.13","1.21.11",false,false,false)+"]";
        check(GitHubReleases.select(json,"1.21.11").version().equals("1.0.10"),"latest compatible uploaded stable asset");
        check(GitHubReleases.select("[]","1.21.11")==null,"no releases");check(GitHubReleases.select("[{\"bad\":true},"+release("1.0.3","1.21.11",false,false,true)+"]","1.21.11").version().equals("1.0.3"),"bad entry doesn't hide good release");
        check(GitHubReleases.select(("["+release("1.0.3","1.21.11",false,false,true)+"]").replace("https://github.com/SpeeDose/tab-studio/releases/tag/","https://evil.example/"),"1.21.11")==null,"unrelated link rejected");
        pass("GitHub payload: compatible Minecraft JAR required; drafts, prereleases, pending assets, malformed entries and unrelated URLs handled");
        var now=new AtomicLong();var notifications=new ArrayList<String>();var incoming=new AtomicReference<>(version("1.0.3"));var calls=new AtomicInteger();
        var service=new UpdateService("1.0.2",now::get,Runnable::run,etag->{calls.incrementAndGet();return new UpdateService.Result(incoming.get(),true,"etag",UpdateService.INTERVAL,200);});
        Object first=new Object();service.tick(first,true,r->notifications.add(r.version()));check(calls.get()==0,"join grace period");now.set(3000);service.tick(first,true,r->notifications.add(r.version()));service.tick(first,true,r->notifications.add(r.version()));
        check(notifications.equals(List.of("1.0.3")),"one join notification");for(int i=0;i<1000;i++)service.tick(first,true,r->notifications.add(r.version()));check(notifications.size()==1&&calls.get()==1,"no spam or per-tick network");
        incoming.set(version("1.0.4"));now.set(service.nextCheckAt());service.tick(first,true,r->notifications.add(r.version()));service.tick(first,true,r->notifications.add(r.version()));check(notifications.equals(List.of("1.0.3","1.0.4")),"new release discovered during same game");
        service.tick(null,false,r->notifications.add(r.version()));Object second=new Object();service.tick(second,false,r->notifications.add(r.version()));now.addAndGet(3000);service.tick(second,true,r->notifications.add(r.version()));check(notifications.equals(List.of("1.0.3","1.0.4","1.0.4")),"one notice on actual reconnect");
        pass("Join notification once; 1000 ticks do not repeat or poll; new release while online; reconnect shows one notice again");
        var queue=new ArrayDeque<Runnable>();now.set(0);var single=new UpdateService("1.0.2",now::get,queue::add,etag->new UpdateService.Result(version("1.0.3"),true,"",300000,200));single.tick(first,true,r->{});now.set(3000);for(int i=0;i<100;i++)single.tick(first,true,r->{});check(queue.size()==1,"only one in-flight request");queue.remove().run();single.tick(first,false,r->{throw new AssertionError("must not notify without ready player");});
        pass("Network worker is independent of render ticks; only one request in flight; no chat before world is ready");
        var server=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);var status=new AtomicInteger(200);var requestTag=new AtomicReference<String>();var authorization=new AtomicReference<String>();
        server.createContext("/releases",exchange->{requestTag.set(exchange.getRequestHeaders().getFirst("If-None-Match"));authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));byte[] body=("["+release("1.0.3","1.21.11",false,false,true)+"]").getBytes(StandardCharsets.UTF_8);int code=status.get();exchange.getResponseHeaders().set("ETag","\"test-tag\"");if(code==429)exchange.getResponseHeaders().set("Retry-After","1800");exchange.sendResponseHeaders(code,code==304?-1:body.length);if(code!=304)exchange.getResponseBody().write(body);exchange.close();});server.start();
        try{
            var client=new GitHubReleases(URI.create("http://localhost:"+server.getAddress().getPort()+"/releases"),"1.21.11");var success=client.fetch("");check(success.status()==200&&success.release().version().equals("1.0.3"),"real HTTP success");status.set(304);check(!client.fetch(success.etag()).modified()&&requestTag.get().equals("\"test-tag\""),"conditional ETag HTTP request");status.set(404);check(client.fetch("").waitMillis()>=1800000,"private repo retries much later");status.set(429);check(client.fetch("").waitMillis()>=1800000,"Retry-After honored");check(authorization.get()==null,"no authorization or embedded tokens");
        }finally{server.stop(0);}
        var headers=HttpHeaders.of(Map.of("x-ratelimit-remaining",List.of("0"),"x-ratelimit-reset",List.of("3600")),(a,b)->true);check(GitHubReleases.retryMillis(headers,0)>=3600000,"rate reset honored");
        pass("Real HTTP: 200, ETag/304, private/404 backoff, 429 Retry-After, rate-limit reset and no credentials");
        now.set(0);var errors=new UpdateService("1.0.2",now::get,Runnable::run,etag->{throw new java.io.IOException("offline");});errors.tick(first,true,r->{throw new AssertionError();});now.set(3000);errors.tick(first,true,r->{throw new AssertionError();});errors.tick(first,true,r->{throw new AssertionError();});check(errors.nextCheckAt()>now.get()+UpdateService.INTERVAL,"offline backoff");pass("Offline/network failures are silent and back off");
        report.append("ALL PASSED\n");Path output=Path.of("build/update-check-results.txt");Files.createDirectories(output.getParent());Files.writeString(output,report.toString());System.out.print(report);
    }
}
