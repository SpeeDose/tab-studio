package com.speedose.tabstudio.updates;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** Anonymous HTTPS requests only: no player/account data, credentials or automatic downloads. */
public final class GitHubReleases implements UpdateService.Source {
    public static final String REPOSITORY="SpeeDose/tab-studio";
    public static final URI ENDPOINT=URI.create("https://api.github.com/repos/"+REPOSITORY+"/releases?per_page=20");
    private final HttpClient http;private final URI endpoint;private final String minecraft;
    public GitHubReleases(){this(ENDPOINT,"1.21.11");}
    public GitHubReleases(URI endpoint,String minecraft){this.endpoint=endpoint;this.minecraft=minecraft;http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();}
    @Override public UpdateService.Result fetch(String etag)throws Exception{
        var builder=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(12)).header("User-Agent","TAB-Studio-update-checker").header("Accept","application/vnd.github+json").header("X-GitHub-Api-Version","2022-11-28").GET();
        if(etag!=null&&!etag.isBlank())builder.header("If-None-Match",etag);
        var response=http.send(builder.build(),HttpResponse.BodyHandlers.ofInputStream());
        int status=response.statusCode();long wait=retryMillis(response.headers(),System.currentTimeMillis());
        String tag=response.headers().firstValue("etag").orElse("");
        try(var stream=response.body()){
            if(status==304)return new UpdateService.Result(null,false,tag,wait,status);
            if(status!=200)return new UpdateService.Result(null,false,"",status==404?Math.max(wait,1_800_000L):wait,status);
            byte[] body=stream.readNBytes(524289);if(body.length>524288)throw new IllegalArgumentException("Release response too large");
            UpdateRelease release=select(new String(body,StandardCharsets.UTF_8),minecraft);
            return new UpdateService.Result(release,true,tag,wait,status);
        }
    }
    public static UpdateRelease select(String json,String minecraft){
        var array=JsonParser.parseString(json).getAsJsonArray();UpdateRelease best=null;
        for(var element:array){try{
            var release=element.getAsJsonObject();if(release.get("draft").getAsBoolean()||release.get("prerelease").getAsBoolean())continue;
            String raw=release.get("tag_name").getAsString();var version=UpdateRelease.parse(raw);if(version.getPrereleaseKey().isPresent())continue;
            String name=raw.startsWith("v")?raw.substring(1):raw;
            boolean asset=false;
            for(var item:release.getAsJsonArray("assets")){var file=item.getAsJsonObject();if(file.get("name").getAsString().equals("tab-studio-fabric-mc"+minecraft+"-"+name+".jar")&&file.get("state").getAsString().equals("uploaded")){asset=true;break;}}
            if(!asset)continue;
            URI page=URI.create(release.get("html_url").getAsString());
            if(!"https".equalsIgnoreCase(page.getScheme())||!"github.com".equalsIgnoreCase(page.getHost())||!page.getPath().toLowerCase(Locale.ROOT).startsWith("/"+REPOSITORY.toLowerCase(Locale.ROOT)+"/releases/tag/"))continue;
            var candidate=new UpdateRelease(name,page);
            if(best==null||version.compareTo(UpdateRelease.parse(best.version()))>0)best=candidate;
        }catch(Exception ignored){/* A malformed or unrelated release must not hide another valid release. */}}
        return best;
    }
    public static long retryMillis(HttpHeaders headers,long now){
        long wait=UpdateService.INTERVAL;
        try{wait=Math.max(wait,Long.parseLong(headers.firstValue("retry-after").orElse("0"))*1000);}catch(NumberFormatException ignored){}
        try{if(headers.firstValue("x-ratelimit-remaining").orElse("1").equals("0"))wait=Math.max(wait,Long.parseLong(headers.firstValue("x-ratelimit-reset").orElse("0"))*1000-now+1000);}catch(NumberFormatException ignored){}
        try{wait=Math.max(wait,Long.parseLong(headers.firstValue("x-poll-interval").orElse("0"))*1000);}catch(NumberFormatException ignored){}
        return Math.clamp(wait,UpdateService.INTERVAL,86_400_000L);
    }
}
