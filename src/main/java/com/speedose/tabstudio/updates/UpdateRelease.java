package com.speedose.tabstudio.updates;
import java.net.URI;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;

public record UpdateRelease(String version,URI page) {
    public static SemanticVersion parse(String value)throws VersionParsingException {
        return SemanticVersion.parse(value.startsWith("v")?value.substring(1):value);
    }
    public boolean newerThan(String current){try{return parse(version).compareTo(parse(current))>0;}catch(VersionParsingException e){return false;}}
}
