package com.speedose.tabstudio.survival;

import java.util.*;
import java.util.regex.Pattern;

/** Pure frame generation shared by the preview and outgoing commands. */
public final class TabStyle {
    private TabStyle() {}
    public enum Target { PREFIX, SUFFIX;
        public String command() { return name().toLowerCase(Locale.ROOT); }
        public String label() { return this == PREFIX ? "Префикс" : "Суффикс"; }
    }
    public enum Effect {
        NONE("Без анимации"), TYPEWRITER("Пишущийся текст"), BLINK("Мигание"), FLOW("Переливание"),
        CASE_WAVE("Волна регистра"), CASE_ALL("Большие / маленькие"), PULSE("Пульсация"),
        SHINE("Бегущий блик"), RAINBOW("Радуга"), SCROLL("Бегущая строка"), SIDES("Живые рамки"), GRADIENT_TONE("Переливка градиента");
        public final String label;
        Effect(String label) { this.label = label; }
    }
    public enum Cursor { NONE("Без курсора", ""), PIPE("Курсор |", "|"), UNDERSCORE("Курсор _", "_");
        public final String label, glyph; Cursor(String label,String glyph){this.label=label;this.glyph=glyph;}
    }
    public static final class Settings {
        public Profile prefix = new Profile(), suffix = new Profile();
        public Playback prefixPlayback = new Playback(), suffixPlayback = new Playback();
        public String owner = "";
        public Profile get(Target target) { return target == Target.PREFIX ? prefix : suffix; }
        public Playback playback(Target target) { return target == Target.PREFIX ? prefixPlayback : suffixPlayback; }
        public void normalize() {
            if (prefix == null) prefix = new Profile(); if (suffix == null) suffix = new Profile();
            prefix.normalize(); suffix.normalize();
            if(prefixPlayback==null)prefixPlayback=new Playback();if(suffixPlayback==null)suffixPlayback=new Playback();
            prefixPlayback.normalize();suffixPlayback.normalize();if(owner==null)owner="";
        }
        public int length() { return maximumLength(prefix) + maximumLength(suffix); }
    }
    public static final class Playback {
        public Profile profile = new Profile();
        public boolean enabled;
        /** A clear is a one-shot action in this connection, never saved as playback. */
        public transient boolean pendingClear;
        public long nextFrame, colorOffset;
        public void normalize(){if(profile==null)profile=new Profile();profile.normalize();nextFrame=Math.max(0,nextFrame);}
    }
    public static final class Profile {
        public String text = "";
        public TabFont font = TabFont.REGULAR;
        public ArrayList<Integer> colors = new ArrayList<>(List.of(0x55FFFF, 0xFF55FF));
        public boolean gradient = true, bold = false, italic = false;
        public Effect effect = Effect.NONE;
        /** Null means an old single-effect profile, migrated lazily. */
        public ArrayList<Effect> effects;
        public int intervalMs = 300, pauseFrames = 5, durationFrames = 40;
        public Cursor cursor = Cursor.NONE;
        /** left|right pairs, separated by semicolons. Spaces are intentional. */
        public String borderPattern = "[|];>|<;<|>";
        /** The root is step 1. Children are independent, non-nested subsequent steps. */
        public ArrayList<Profile> steps = new ArrayList<>();
        public List<Profile> sequence(){var result=new ArrayList<Profile>();result.add(this);if(steps!=null)result.addAll(steps);return result;}
        public Profile copyStep(){Profile p=copy();p.steps.clear();return p;}

        public Profile copy() {
            Profile p = new Profile(); p.text = text; p.colors = new ArrayList<>(colors); p.gradient = gradient;
            p.bold = bold; p.italic = italic; p.effect = effect; p.effects=effects==null?null:new ArrayList<>(effects);p.intervalMs = intervalMs; p.pauseFrames = pauseFrames;
            p.font=font;p.durationFrames=durationFrames;p.cursor=cursor;p.borderPattern=borderPattern;
            p.steps=new ArrayList<>();if(steps!=null)for(var step:steps)p.steps.add(step.copyStep());return p;
        }
        public EnumSet<Effect> selectedEffects(){
            EnumSet<Effect> result=EnumSet.noneOf(Effect.class);
            if(effects==null){if(effect!=null&&effect!=Effect.NONE)result.add(effect);}else for(Effect e:effects)if(e!=null&&e!=Effect.NONE)result.add(e);
            if(result.contains(Effect.CASE_WAVE))result.remove(Effect.CASE_ALL);
            if(result.contains(Effect.RAINBOW))result.remove(Effect.FLOW);
            return result;
        }
        public boolean has(Effect e){return selectedEffects().contains(e);}
        public boolean animated(){return !selectedEffects().isEmpty()||(steps!=null&&!steps.isEmpty());}
        public void toggle(Effect e){
            var selected=selectedEffects();
            if(e==Effect.NONE)selected.clear();else if(!selected.remove(e)){
                if(e==Effect.CASE_ALL)selected.remove(Effect.CASE_WAVE);if(e==Effect.CASE_WAVE)selected.remove(Effect.CASE_ALL);
                if(e==Effect.FLOW)selected.remove(Effect.RAINBOW);if(e==Effect.RAINBOW)selected.remove(Effect.FLOW);
                selected.add(e);
            }
            effects=new ArrayList<>(selected);effect=Effect.NONE;
        }
        public void normalize() {
            normalizeStep();
            if(steps==null)steps=new ArrayList<>();steps.removeIf(Objects::isNull);
            while(steps.size()>15)steps.removeLast();
            for(var step:steps){step.steps=new ArrayList<>();step.normalizeStep();}
        }
        private void normalizeStep() {
            if(font==null)font=TabFont.REGULAR;
            if(cursor==null)cursor=Cursor.NONE;if(borderPattern==null)borderPattern="[|];>|<;<|>";
            durationFrames=Math.clamp(durationFrames,1,600);
            if (text == null) text = ""; if (colors == null) colors = new ArrayList<>();
            colors.removeIf(Objects::isNull); while (colors.size() > 16) colors.removeLast();
            if (colors.isEmpty()) colors.add(0x55FFFF); colors.replaceAll(c -> c & 0xFFFFFF);
            if (effect == null) effect = Effect.NONE;
            effects=new ArrayList<>(selectedEffects());effect=Effect.NONE;
            intervalMs = Math.clamp(intervalMs, 150, 3000); pauseFrames = Math.clamp(pauseFrames, 0, 30);
        }
    }
    private static final Pattern CODES = Pattern.compile("(?i)[&§]x(?:[&§][0-9a-f]){6}|[&§]#[0-9a-f]{6}|[&§][0-9a-fk-or]");
    public static String plain(String text) { return CODES.matcher(text == null ? "" : text).replaceAll(""); }
    public static int visibleLength(String text) { String p = plain(text); return p.codePointCount(0, p.length()); }
    public record Glyph(String text, int color, boolean bold, boolean italic, boolean underline, boolean strike, boolean obfuscated) {}
    public static List<Glyph> parse(String text) {
        ArrayList<Glyph> result = new ArrayList<>(); int color = 0xFFFFFF;
        boolean bold = false, italic = false, underline = false, strike = false, obfuscated = false;
        var matcher = CODES.matcher(text); int pos = 0;
        while (pos < text.length()) {
            matcher.region(pos, text.length());
            if (matcher.lookingAt()) {
                String code = matcher.group().replace('§', '&'); char kind = Character.toLowerCase(code.charAt(1));
                if (kind == '#' || kind == 'x' || "0123456789abcdef".indexOf(kind) >= 0 || kind == 'r') {
                    color = kind == '#' ? Integer.parseInt(code.substring(2), 16) : kind == 'x' ? Integer.parseInt(code.substring(2).replace("&", ""), 16)
                            : kind == 'r' ? 0xFFFFFF : VANILLA["0123456789abcdef".indexOf(kind)];
                    bold = italic = underline = strike = obfuscated = false;
                } else switch (kind) { case 'l' -> bold = true; case 'o' -> italic = true; case 'n' -> underline = true; case 'm' -> strike = true; case 'k' -> obfuscated = true; }
                pos = matcher.end();
            } else {
                int cp = text.codePointAt(pos); pos += Character.charCount(cp);
                result.add(new Glyph(new String(Character.toChars(cp)), color, bold, italic, underline, strike, obfuscated));
            }
        }
        return result;
    }
    public static final int[] VANILLA = {0,0x0000AA,0x00AA00,0x00AAAA,0xAA0000,0xAA00AA,0xFFAA00,0xAAAAAA,0x555555,0x5555FF,0x55FF55,0x55FFFF,0xFF5555,0xFF55FF,0xFFFF55,0xFFFFFF};
    public record Position(Profile profile,int index,long frame) {}
    public static int cycleFrames(Profile p){return p.has(Effect.TYPEWRITER)?Math.max(1,2*visibleLength(p.text)+p.pauseFrames):Math.clamp(p.durationFrames,1,600);}
    public static Position position(Profile root,long frame){
        var all=root.sequence();if(all.size()==1)return new Position(root,0,Math.max(0,frame));
        long total=all.stream().mapToLong(TabStyle::cycleFrames).sum(),at=Math.max(0,frame)%total;
        for(int i=0;i<all.size();i++){var step=all.get(i);int length=cycleFrames(step);if(at<length)return new Position(step,i,at);at-=length;}
        throw new IllegalStateException("Empty sequence");
    }
    public static long previewFrame(Profile root,long elapsedMs){
        var all=root.sequence();if(all.size()==1)return Math.max(0,elapsedMs)/root.intervalMs;
        long duration=all.stream().mapToLong(p->(long)cycleFrames(p)*p.intervalMs).sum(),at=Math.max(0,elapsedMs)%duration,base=0;
        for(var step:all){long length=(long)cycleFrames(step)*step.intervalMs;if(at<length)return base+at/step.intervalMs;at-=length;base+=cycleFrames(step);}
        return 0;
    }
    public static int interval(Profile p,long frame){return position(p,frame).profile.intervalMs;}
    public static List<String[]> borders(Profile p){
        var out=new ArrayList<String[]>();
        if(p.borderPattern!=null)for(String pair:p.borderPattern.split(";",-1)){var sides=pair.split("\\|",-1);if(sides.length==2)out.add(sides);}
        return out;
    }
    public static List<Glyph> frame(Profile root, long frame) {var at=position(root,frame);return stepFrame(at.profile,at.frame,at.frame,false);}
    public static List<Glyph> frame(Profile root,long frame,long colorOffset,boolean full){var at=position(root,frame);return stepFrame(at.profile,at.frame,at.frame+colorOffset,full);}
    /** Keep the current sequence step; seek to its fully typed hold rather than restarting it. */
    public static long fullFrame(Profile root,long frame){
        var at=position(root,frame);var p=at.profile;if(!p.has(Effect.TYPEWRITER))return frame;
        int n=visibleLength(p.text);long phase=at.frame%cycleFrames(p);
        if(phase>=n&&phase<=n+p.pauseFrames)return frame;
        long delta=n-phase;return frame>Long.MAX_VALUE-Math.max(0,delta)?n:frame+delta;
    }
    private static List<Glyph> stepFrame(Profile p,long frame,long colorsFrame,boolean full){
        List<Glyph> body=parse(p.text);int n=body.size();long f=Math.max(0,frame);int end=n;var selected=p.selectedEffects();
        boolean typing=selected.contains(Effect.TYPEWRITER);
        if(typing&&!full){int phase=(int)(f%cycleFrames(p));end=phase<=n?phase:phase<=n+p.pauseFrames?n:2*n+p.pauseFrames-phase;}
        if(!full&&selected.contains(Effect.BLINK)&&(typing?f%8>=6:f%2==1))return List.of();
        var original=new ArrayList<Glyph>();
        boolean decorate=selected.contains(Effect.SIDES)&&(!typing||end>0);
        var sides=borders(p);String[] pair=sides.isEmpty()?new String[]{"",""}:sides.get((int)(f%sides.size()));
        if(decorate)original.addAll(parse(pair[0]));
        for(int i=0;i<end;i++){
            Glyph g=body.get(selected.contains(Effect.SCROLL)?(i+(int)(f%Math.max(1,n)))%n:i);String text=g.text;
            if(selected.contains(Effect.CASE_ALL))text=f%2==0?text.toUpperCase(Locale.ROOT):text.toLowerCase(Locale.ROOT);
            if(selected.contains(Effect.CASE_WAVE))text=i==f%Math.max(1,n)?text.toUpperCase(Locale.ROOT):text.toLowerCase(Locale.ROOT);
            text=p.font.transform(text);
            original.add(new Glyph(text,g.color,g.bold,g.italic,g.underline,g.strike,g.obfuscated));
        }
        if(typing&&p.cursor!=null)original.addAll(parse(p.cursor.glyph));
        if(decorate)original.addAll(parse(pair[1]));
        ArrayList<Glyph> out=new ArrayList<>();int size=original.size();
        for(int i=0;i<size;i++){
            Glyph g=original.get(i);double at=size<=1?0:(double)i/(size-1);
            int color=p.gradient?gradient(p.colors,at):g.color;
            if(selected.contains(Effect.FLOW))color=cyclicGradient(p.colors,(double)i/Math.max(1,size)+(colorsFrame%64)/64.0);
            if(selected.contains(Effect.RAINBOW))color=java.awt.Color.HSBtoRGB((float)((at+(colorsFrame%64)/64.0)%1),.75f,1f)&0xFFFFFF;
            if(selected.contains(Effect.GRADIENT_TONE)){
                double tone=-Math.sin((colorsFrame%64)*Math.PI/32);
                color=tone<0?mix(color,0x000000,-tone*.65):mix(color,0xFFFFFF,tone*.5);
            }
            if(selected.contains(Effect.PULSE))color=mix(0x111111,color,.35+.65*(.5+.5*Math.cos(colorsFrame*Math.PI/16)));
            if(selected.contains(Effect.SHINE))color=mix(color,0xFFFFFF,Math.max(0,1-Math.abs(i-(colorsFrame%(size+4)-2))/2.0));
            out.add(new Glyph(g.text,color,p.bold||p.font.bold||g.bold,p.italic||p.font.italic||g.italic,g.underline,g.strike,g.obfuscated));
        }
        return out;
    }
    public static int gradient(List<Integer> colors, double at) {
        if (colors.size() == 1) return colors.getFirst();
        double point = Math.clamp(at, 0, 1) * (colors.size() - 1); int index = Math.min(colors.size() - 2, (int)point);
        return mix(colors.get(index), colors.get(index + 1), point - index);
    }
    /** Closed ring, including last -> first; cosine easing removes the hard wrap. */
    public static int cyclicGradient(List<Integer> colors,double at){
        if(colors.size()==1)return colors.getFirst();
        double point=(at-Math.floor(at))*colors.size();int index=(int)point;
        return mix(colors.get(index),colors.get((index+1)%colors.size()),(.5-.5*Math.cos((point-index)*Math.PI)));
    }
    private static int mix(int a, int b, double t) {
        int r = (int)(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int)(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int v = (int)((a & 255) * (1 - t) + (b & 255) * t); return (r << 16) | (g << 8) | v;
    }
    public static String command(Target target, Profile profile, long frame) {
        return command(target,frame(profile,frame));
    }
    public static String command(Target target,Profile profile,long frame,long colorOffset,boolean full){return command(target,frame(profile,frame,colorOffset,full));}
    private static String command(Target target,List<Glyph> glyphs){
        if (glyphs.isEmpty()) return "tab " + target.command() + " clear";
        StringBuilder text = new StringBuilder();
        for (Glyph g : glyphs) {
            text.append(String.format(Locale.ROOT, "&#%06X", g.color));
            if (g.bold) text.append("&l"); if (g.italic) text.append("&o");
            if (g.underline) text.append("&n"); if (g.strike) text.append("&m"); if (g.obfuscated) text.append("&k"); text.append(g.text);
        }
        if (target == Target.PREFIX) text.append("&7"); return "tab " + target.command() + " set " + text;
    }
    public static String validate(Settings settings, Target target) {
        for(var slot:Target.values())if(maximumLength(settings.get(slot))>16)return slot.label()+": больше 16 символов. Учитываются все шаги, рамки и курсор. У каждого поля свой лимит.";
        for(var slot:Target.values())for(var p:settings.get(slot).sequence()){
            if((p.text+p.borderPattern).codePoints().anyMatch(cp->Character.isISOControl(cp)||cp==0x2028||cp==0x2029))return "Нужна одна строка без управляющих символов.";
            if(p.has(Effect.SIDES)){
                String[] patterns=p.borderPattern.split(";",-1);
                if(patterns.length>16||borders(p).size()!=patterns.length)return "Рамки: укажите до 16 пар в формате [|];>|<;<|>. Знак | разделяет левую и правую часть.";
            }
            var step=p.copyStep();
            for(int f=0;f<128;f++)if(command(slot,step,f).length()>256)return "Команда длиннее 256 символов. Уберите стили или сократите текст.";
        }
        return "";
    }
    /** Conservative across every step: independent slots may reach their longest frames together. */
    public static int maximumLength(Profile root){
        int max=0;
        for(var p:root.sequence()){
            String text=plain(p.text);int length=visibleLength(text);
            if(p.has(Effect.CASE_ALL)||p.has(Effect.CASE_WAVE))length=Math.max(length,text.codePoints().map(cp->{String v=new String(Character.toChars(cp));return Math.max(visibleLength(v.toUpperCase(Locale.ROOT)),visibleLength(v.toLowerCase(Locale.ROOT)));}).sum());
            if(p.has(Effect.TYPEWRITER)&&p.cursor!=null)length+=visibleLength(p.cursor.glyph);
            if(p.has(Effect.SIDES))length+=borders(p).stream().mapToInt(b->visibleLength(b[0])+visibleLength(b[1])).max().orElse(0);
            max=Math.max(max,length);
        }
        return max;
    }
}
