package com.speedose.tabstudio.survival;

/** Portable letter styles: vanilla formatting or Unicode characters sent to the server.
 * One input code point stays one code point; unsupported alphabets are preserved. */
public enum TabFont {
    REGULAR("Обычный",0,false,false), BOLD("Жирный",0,true,false),
    ITALIC("Курсив",0,false,true), BOLD_ITALIC("Жирный курсив",0,true,true),
    SMALL_CAPS("Малые заглавные",-1,false,false), FULLWIDTH("Широкий",-2,false,false),
    CIRCLED("В кружках",-3,false,false), SUPERSCRIPT("Надстрочный",-4,false,false),
    MATH_BOLD("Unicode • жирный",0x1D400,false,false),
    MATH_BOLD_ITALIC("Unicode • жирный курсив",0x1D468,false,false),
    SCRIPT("Каллиграфия",0x1D4D0,false,false), FRAKTUR("Готика",0x1D56C,false,false),
    SANS("Без засечек",0x1D5A0,false,false), SANS_BOLD("Без засечек • жирный",0x1D5D4,false,false),
    SANS_ITALIC("Без засечек • курсив",0x1D608,false,false),
    SANS_BOLD_ITALIC("Без засечек • жирный курсив",0x1D63C,false,false),
    MONOSPACE("Моноширинный",0x1D670,false,false);
    public final String label;public final boolean bold,italic;private final int start;
    TabFont(String label,int start,boolean bold,boolean italic){this.label=label;this.start=start;this.bold=bold;this.italic=italic;}
    public boolean unicode(){return start!=0;}
    public String transform(String text){var out=new StringBuilder();text.codePoints().forEach(cp->out.appendCodePoint(letter(cp)));return out.toString();}
    private int letter(int cp){
        int lower=cp>='A'&&cp<='Z'?cp+32:cp,index=lower-'a';
        if(start>0){if(cp>='A'&&cp<='Z')return start+cp-'A';if(cp>='a'&&cp<='z')return start+26+cp-'a';return cp;}
        if(start==-2&&cp>=33&&cp<=126)return cp+0xFEE0;
        if(start==-3){if(cp>='A'&&cp<='Z')return 0x24B6+cp-'A';if(cp>='a'&&cp<='z')return 0x24D0+cp-'a';if(cp>='1'&&cp<='9')return 0x2460+cp-'1';if(cp=='0')return 0x24EA;}
        if(index>=0&&index<26){
            String map=start==-1?"ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ":start==-4?"ᵃᵇᶜᵈᵉᶠᵍʰⁱʲᵏˡᵐⁿᵒᵖᑫʳˢᵗᵘᵛʷˣʸᶻ":"";
            if(!map.isEmpty())return map.codePointAt(map.offsetByCodePoints(0,index));
        }
        if(start==-4&&cp>='0'&&cp<='9')return "⁰¹²³⁴⁵⁶⁷⁸⁹".charAt(cp-'0');
        return cp;
    }
}
