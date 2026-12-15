package com.speedose.tabstudio.survival;

import java.util.*;

/** Named, searchable Unicode symbols. No resource pack is required by the catalog. */
public final class TabSymbols {
    private TabSymbols() {}
    public record Symbol(String glyph, String names) {}
    public static final List<Symbol> ALL = new ArrayList<>();
    static {
        // Kaomoji parts and compact expressions, including the cat-like faces in the TAB examples.
        group("₀₁₂₃₄₅₆₇₈₉ᓚᘏᗢﻌ･ˬεʒωΩᵕᴥ꒳ᗜᗝ๑ʕʔฅᐢᆺᐡ╹◕‿﹏≧≦≽≼", "face cat kaomoji мордочка кот каомодзи лицо");
        for(String face:List.of("ᓚᘏᗢ","ฅ^•ﻌ•^ฅ","(=^･ω･^=)","ᗜˬᗜ","(ФωФ)","(๑•﹏•๑)","(◕‿◕)","(ᵔᴥᵔ)","ʕ•ᴥ•ʔ","(>ω<)",">ω<","(｡•ω•｡)","(≧▽≦)","(╹◡╹)","(¬‿¬)","¯\\_(ツ)_/¯","ε><ʒ","(づ｡◕‿◕｡)づ","(ง•̀_•́)ง"))
            ALL.add(new Symbol(face,"face cat smile kaomoji кот лицо улыбка каомодзи "+face));
        group("⌜⌝⌞⌟⌈⌉⌊⌋❬❭❮❯❰❱❲❳⟦⟧⟨⟩⟪⟫〈〉《》「」『』〔〕〖〗〘〙〚〛", "bracket frame рамка скобка");
        group("╭╮╰╯┌┐└┘─━│┃┄┅┆┇═║╔╗╚╝", "line border frame линия рамка");
        group("ᛉᛟᚨᚱᚾᛏᛒᛖᛗᛚᛞᚠ", "rune runic руна руны");
        group("♥♡❤❥❣", "heart love сердце любовь");
        group("⚔", "sword weapon меч оружие");
        group("⚒⛏⚙", "tools gear pickaxe инструменты шестерня кирка");
        group("⚖", "scales весы");group("⚑⚐", "flag флаг");
        group("★☆✦✧✩✪✫✬✭✮✯✰", "star sparkle звезда искра");
        group("☀☼", "sun солнце");group("☽☾", "moon луна");group("☁", "cloud облако");
        group("☂☔", "umbrella rain зонт дождь");group("❄❅❆", "snowflake snow снежинка снег");
        group("☃", "snowman снеговик");group("⚡", "lightning молния");
        group("♔♕♚♛♖♜♗♝♘♞♙♟", "chess crown king queen шахматы корона король королева");
        group("♠♤♣♧♦♢", "cards spade club diamond карты пики трефы бубны алмаз");
        group("♪♫♬♩♭♮♯", "music note музыка нота");
        group("✓✔✕✖✗✘✚✛✜✝✞✟", "check cross plus tick галочка крест плюс");
        group("←↑→↓↔↕↖↗↘↙⇐⇑⇒⇓⇔⇕➜➤➔➟➠➥➦➧➨➩➪", "arrow direction стрелка направление");
        group("●○◉◎◌◍◐◑◒◓◔◕◖◗", "circle round dot круг точка");
        group("■□▪▫▣▤▥▦▧▨▩", "square box квадрат рамка");
        group("▲△▶▷▼▽◀◁◆◇◈◊", "triangle diamond geometric треугольник ромб геометрия");
        group("✿❀❁❂❃❇❈❉❊❋", "flower blossom цветок узор");
        group("☺☻☹☠☮☯⚠☢☣", "face smile skull peace danger лицо улыбка череп мир опасность");
        group("∞≈≠≤≥±÷×√∑∏∆∇∂∫πΩµ", "math infinity mathematics математика бесконечность");
        group("①②③④⑤⑥⑦⑧⑨⑩❶❷❸❹❺❻❼❽❾❿", "number digit circle число цифра круг");
        group("【】『』「」〈〉《》〔〕〖〗", "bracket frame скобка рамка");
        group("░▒▓█▌▐▀▄▁▂▃▅▆▇", "block shade bar блок полоса тень");
        group("☕⌛⌚✉✎✏✐✂☎☏⌂⌘⌨⏣", "coffee time clock mail pencil scissors phone home кофе время часы почта карандаш ножницы телефон дом");
    }
    private static void group(String glyphs, String names) {
        glyphs.codePoints().forEach(cp -> { String glyph = new String(Character.toChars(cp));
            if (ALL.stream().noneMatch(s -> s.glyph.equals(glyph))) ALL.add(new Symbol(glyph, names + " " + Character.getName(cp).toLowerCase(Locale.ROOT)));
        });
    }
    public static List<Symbol> search(String query) {
        String q = query.strip().toLowerCase(Locale.ROOT).replace('ё', 'е');
        return ALL.stream().filter(s -> q.isEmpty() || s.glyph.equals(q) || s.names.replace('ё', 'е').contains(q)).toList();
    }
}
