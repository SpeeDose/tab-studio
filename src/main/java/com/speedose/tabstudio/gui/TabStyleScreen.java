package com.speedose.tabstudio.gui;

import com.speedose.tabstudio.survival.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Live editor with modal symbol browser; drafts never send commands. */
public final class TabStyleScreen extends Screen {
    private static final int GOLD=0xFFD6A935, WHITE=0xFFE8E8E8, MUTED=0xFF999999, RED=0xFFFF7777;
    private final Screen parent;
    private final TabStyle.Settings settings=StudioRuntime.config.tabStyle;
    private TabStyle.Target target=TabStyle.Target.SUFFIX;
    private int x,y,w,h,tab,selectedColor,scroll,symbolPage,guideScroll,selectedStep;
    private int modal; // 1 symbols, 2 guide
    private String symbolQuery="", colorError="";
    private TextFieldWidget input,hex,search;
    private final ArrayList<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable action) {}
    private long previewStart=System.currentTimeMillis();
    private String validationKey="",validationError="";
    public TabStyleScreen(Screen parent) { super(Text.literal("TAB Studio • префикс и суффикс")); this.parent=parent; settings.normalize(); }
    private TabStyle.Profile root(){return settings.get(target);}
    private TabStyle.Profile profile(){var all=root().sequence();selectedStep=Math.clamp(selectedStep,0,all.size()-1);return all.get(selectedStep);}
    private void selectStep(int index){selectedStep=index;selectedColor=0;colorError="";input.setText(profile().text);syncHex();previewStart=System.currentTimeMillis();}
    private void replaceSequence(List<TabStyle.Profile> all){var first=all.getFirst();first.steps=new ArrayList<>(all.subList(1,all.size()));if(target==TabStyle.Target.PREFIX)settings.prefix=first;else settings.suffix=first;selectStep(Math.min(selectedStep,all.size()-1));}
    private void addStep(boolean duplicate){if(root().sequence().size()>=16)return;var added=duplicate?profile().copyStep():new TabStyle.Profile();root().steps.add(added);selectStep(root().steps.size());}
    private void moveStep(int offset){var all=root().sequence();int dest=selectedStep+offset;if(dest<0||dest>=all.size())return;for(var p:all)p.steps=new ArrayList<>();Collections.swap(all,selectedStep,dest);selectedStep=dest;replaceSequence(all);}
    private void deleteStep(){var all=root().sequence();if(all.size()==1)return;all.remove(selectedStep);for(var p:all)p.steps=new ArrayList<>();replaceSequence(all);}

    @Override public boolean shouldPause(){return false;}
    @Override public void close(){StudioRuntime.config.save();client.setScreen(parent);}
    @Override public void removed(){StudioRuntime.config.save();}
    @Override protected void init(){
        w=Math.min(900,width-24);h=Math.min(580,height-24);x=(width-w)/2;y=(height-h)/2;
        input=new TextFieldWidget(textRenderer,x+18,inputY(),w-122,22,Text.literal("Текст префикса или суффикса"));
        input.setMaxLength(1024);input.setText(profile().text);
        input.setPlaceholder(Text.literal("Введите текст…"));
        input.setChangedListener(s->{profile().text=s;previewStart=System.currentTimeMillis();});addSelectableChild(input);
        hex=new TextFieldWidget(textRenderer,0,0,96,20,Text.literal("HEX цвет"));hex.setMaxLength(7);
        hex.setText(String.format(Locale.ROOT,"#%06X",profile().colors.get(Math.min(selectedColor,profile().colors.size()-1))));
        hex.setChangedListener(s->{
            if(s.matches("#?[0-9a-fA-F]{6}")){profile().colors.set(selectedColor,Integer.parseInt(s.replace("#",""),16));colorError="";}
            else colorError="HEX: 6 цифр, например #55FFFF";
        });addSelectableChild(hex);
        search=new TextFieldWidget(textRenderer,0,0,100,22,Text.literal("Поиск символов на русском и английском"));
        search.setMaxLength(80);search.setText(symbolQuery);search.setPlaceholder(Text.literal("heart / сердце / sword / меч…"));
        search.setChangedListener(s->{symbolQuery=s;symbolPage=0;});addSelectableChild(search);
        updateFields();setFocused(input);
    }
    private void updateFields(){
        input.active=modal==0;hex.active=modal==0;hex.visible=modal==0&&tab==0;
        search.active=search.visible=modal==1;
    }
    private void switchTarget(TabStyle.Target t){
        target=t;selectedStep=0;selectedColor=0;scroll=0;colorError="";input.setText(profile().text);syncHex();previewStart=System.currentTimeMillis();
    }
    private void syncHex(){selectedColor=Math.clamp(selectedColor,0,profile().colors.size()-1);hex.setText(String.format(Locale.ROOT,"#%06X",profile().colors.get(selectedColor)));}
    private void openModal(int value){modal=value;updateFields();setFocused(value==1?search:null);}
    private void closeModal(){modal=0;updateFields();setFocused(input);}
    private void label(DrawContext c,String text,int bx,int by,int color){c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(text,w-36),bx,by,color);}
    private void button(DrawContext c,int mx,int my,int bx,int by,int bw,int bh,String text,boolean selected,boolean enabled,Runnable action){
        boolean hover=inside(mx,my,bx,by,bw,bh);
        c.fill(bx,by,bx+bw,by+bh,selected?0xFF3A321E:hover&&enabled?0xFF363636:0xFF272727);
        StudioUi.outline(c,bx,by,bw,bh,selected?GOLD:hover&&enabled?0xFF8F7430:0xFF444444);
        c.drawCenteredTextWithShadow(textRenderer,textRenderer.trimToWidth(text,Math.max(1,bw-8)),bx+bw/2,by+(bh-8)/2,enabled?selected?GOLD:WHITE:0xFF666666);
        if(enabled)hits.add(new Hit(bx,by,bw,bh,action));
    }
    private void btn(DrawContext c,int mx,int my,int bx,int by,int bw,String text,Runnable action){button(c,mx,my,bx,by,bw,22,text,false,true,action);}
    private boolean compact(){return h<400;}
    private boolean tiny(){return h<280;}
    private int inputY(){return y+(tiny()?56:83);}
    private int contentTop(){return y+(tiny()?117:148);}
    private int contentBottom(){return y+h-(compact()?72:132);}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        hits.clear();c.fill(0,0,width,height,0x99000000);
        c.fill(x,y,x+w,y+h,0xF0171717);StudioUi.outline(c,x,y,w,h,GOLD);
        label(c,"TAB STUDIO  "+StudioRuntime.VERSION,x+18,y+14,GOLD);if(!compact())label(c,"by SpeeDose • Survival",x+18,y+29,MUTED);
        btn(c,mx,my,x+w-84,y+13,66,"Гайд",()->openModal(2));
        int tw=Math.min(150,(w-44)/2);
        for(var t:TabStyle.Target.values())button(c,mx,my,x+18+t.ordinal()*(tw+8),y+(tiny()?30:49),tw,22,t.label()+(StudioRuntime.tabStyle.running(t)?" ●":""),target==t,true,()->switchTarget(t));
        input.render(c,mx,my,delta);
        btn(c,mx,my,x+w-96,inputY(),78,"♥ Символы",()->openModal(1));
        String count="Шаг "+(selectedStep+1)+" / "+root().sequence().size()+"   •   Префикс: "+TabStyle.maximumLength(settings.prefix)+" / 16   •   Суффикс: "+TabStyle.maximumLength(settings.suffix)+" / 16";
        label(c,count,x+18,y+(tiny()?82:112),Math.max(TabStyle.maximumLength(settings.prefix),TabStyle.maximumLength(settings.suffix))>16?RED:MUTED);
        int tabW=Math.min(150,(w-60)/4);
        String[] tabs={"Цвета и градиент","Эффекты анимации","Шаги цикла","Шрифты"};
        for(int i=0;i<tabs.length;i++){int index=i;button(c,mx,my,x+18+i*(tabW+8),y+(tiny()?96:127),tabW,18,tabs[i],tab==i,true,()->{tab=index;scroll=0;updateFields();});}
        c.fill(x+12,contentTop(),x+w-12,contentBottom(),0xFF222222);
        c.enableScissor(x+13,contentTop(),x+w-13,contentBottom());
        int before=hits.size();
        if(tab==0)drawColors(c,mx,my,delta);else if(tab==1)drawEffects(c,mx,my);else if(tab==2)drawSequence(c,mx,my);else drawFonts(c,mx,my);
        c.disableScissor();
        // Clip hit areas together with their drawn controls.
        for(int i=hits.size()-1;i>=before;i--){Hit hit=hits.get(i);int top=Math.max(hit.y,contentTop()),bottom=Math.min(hit.y+hit.h,contentBottom());
            if(top>=bottom)hits.remove(i);else hits.set(i,new Hit(hit.x,top,hit.w,bottom-top,hit.action));}
        if(contentBottom()-contentTop()<contentHeight())label(c,"Прокрутка колёсиком ↓",x+w-155,contentBottom()-11,MUTED);
        drawPreview(c);
        String error=validation();
        int footer=y+h-37,bw=(w-60)/5;
        btn(c,mx,my,x+18,footer,bw,"‹ Назад",this::close);
        button(c,mx,my,x+26+bw,footer,bw,22,"Применить",true,error.isEmpty()&&colorError.isEmpty(),()->StudioRuntime.tabStyle.apply(target));
        btn(c,mx,my,x+34+2*bw,footer,bw,"Стоп",()->StudioRuntime.tabStyle.stop(target));
        btn(c,mx,my,x+42+3*bw,footer,bw,"Очистить",()->StudioRuntime.tabStyle.clear(target));
        btn(c,mx,my,x+50+4*bw,footer,bw,"Копировать",()->client.keyboard.setClipboard("/"+TabStyle.command(target,root(),0)));
        String status=!error.isEmpty()?error:!colorError.isEmpty()?colorError:StudioRuntime.tabStyle.context.evidence+" • "+StudioRuntime.tabStyle.status;
        c.enableScissor(x+18,y+h-65,x+w-18,y+h-40);
        int sy=y+h-64;for(var line:textRenderer.wrapLines(Text.literal(status),w-36)){c.drawTextWithShadow(textRenderer,line,x+18,sy,!error.isEmpty()||!colorError.isEmpty()?RED:MUTED);sy+=10;}
        c.disableScissor();
        if(modal!=0){hits.clear();c.fill(x+1,y+1,x+w-1,y+h-1,0xCC000000);if(modal==1)drawSymbols(c,mx,my,delta);else drawGuide(c,mx,my);}
    }
    private String validation(){
        String next=new com.google.gson.Gson().toJson(settings.prefix)+new com.google.gson.Gson().toJson(settings.suffix);
        if(!next.equals(validationKey)){validationKey=next;validationError=TabStyle.validate(settings,target);}return validationError;
    }
    private int colorColumns(){return Math.max(1,(w-48)/34);}
    private int colorRows(){return (profile().colors.size()+colorColumns()-1)/colorColumns();}
    private int contentHeight(){return tab==3?90+((TabFont.values().length+(w<400?1:2)-1)/(w<400?1:2))*54:tab==2?120+root().sequence().size()*36:tab==0?240+colorRows()*30:((TabStyle.Effect.values().length+(w<520?2:3)-1)/(w<520?2:3))*27+230;}
    private void drawColors(DrawContext c,int mx,int my,float delta){
        var p=profile();int left=x+24,top=contentTop()+10-scroll,cols=colorColumns();
        button(c,mx,my,left,top,Math.min(230,w-48),22,p.gradient?"Градиент: ВКЛ":"Градиент: ВЫКЛ • цвета из текста",p.gradient,true,()->p.gradient=!p.gradient);
        label(c,"Цвета: "+p.colors.size()+" / 16 • нажмите на цвет для настройки",left,top+31,MUTED);
        for(int i=0;i<p.colors.size();i++){
            int index=i,bx=left+i%cols*34,by=top+46+i/cols*30;
            button(c,mx,my,bx,by,28,26,"",i==selectedColor,true,()->{selectedColor=index;syncHex();});
            c.fill(bx+4,by+4,bx+24,by+22,0xFF000000|p.colors.get(i));
        }
        int row=top+50+colorRows()*30;
        hex.setX(left);hex.setY(row);hex.visible=modal==0&&row>=contentTop()&&row+20<=contentBottom();if(hex.visible)hex.render(c,mx,my,delta);
        int b=left+104;
        button(c,mx,my,b,row,28,22,"+",false,p.colors.size()<16,()->{p.colors.add(p.colors.get(selectedColor));selectedColor=p.colors.size()-1;syncHex();});
        button(c,mx,my,b+34,row,28,22,"−",false,p.colors.size()>1,()->{p.colors.remove(selectedColor);syncHex();});
        button(c,mx,my,b+68,row,28,22,"←",false,selectedColor>0,()->{Collections.swap(p.colors,selectedColor,selectedColor-1);selectedColor--;syncHex();});
        button(c,mx,my,b+102,row,28,22,"→",false,selectedColor<p.colors.size()-1,()->{Collections.swap(p.colors,selectedColor,selectedColor+1);selectedColor++;syncHex();});
        btn(c,mx,my,left,row+28,132,"Создать цвет…",this::editSelectedColor);
        label(c,"Палитра Minecraft • заменяет выбранный цвет",left,row+59,MUTED);
        int paletteCols=Math.max(1,(w-48)/27);
        for(int i=0;i<TabStyle.VANILLA.length;i++){
            int color=TabStyle.VANILLA[i],bx=left+i%paletteCols*27,by=row+74+i/paletteCols*25;
            button(c,mx,my,bx,by,23,21,"",false,true,()->{p.colors.set(selectedColor,color);syncHex();});c.fill(bx+3,by+3,bx+20,by+18,0xFF000000|color);
        }
        int presets=row+80+((16+paletteCols-1)/paletteCols)*25;
        String[] names={"Океан","Закат","Пастель","Лес"};int[][] colors={{0x1245FF,0x55FFFF},{0xFF5050,0xFFAA00,0xFF55FF},{0xB4C7FF,0xFFB4E6,0xFFF0B4},{0x115522,0x55FF55,0xFFFF55}};
        int pw=Math.min(104,(w-68)/4);
        for(int i=0;i<names.length;i++){int index=i;btn(c,mx,my,left+i*(pw+6),presets,pw,names[i],()->{p.colors=new ArrayList<>();for(int col:colors[index])p.colors.add(col);selectedColor=0;syncHex();});}
        for(int i=0;i<w-48;i++)c.fill(left+i,presets+30,left+i+1,presets+36,0xFF000000|TabStyle.gradient(p.colors,(double)i/Math.max(1,w-49)));
    }
    private void editSelectedColor(){
        int index=selectedColor;var p=profile();
        client.setScreen(new ColorEditorScreen(this,p.colors.get(index),value->{p.colors.set(index,value&0xFFFFFF);colorError="";}));
    }
    private void drawEffects(DrawContext c,int mx,int my){
        var p=profile();int left=x+24,top=contentTop()+10-scroll,cols=w<520?2:3,bw=(w-54-(cols-1)*6)/cols;
        label(c,"Выберите несколько эффектов • повторное нажатие выключает",left,top,MUTED);top+=18;
        var effects=TabStyle.Effect.values();
        for(int i=0;i<effects.length;i++){var e=effects[i];boolean enabled=e==TabStyle.Effect.NONE?p.selectedEffects().isEmpty():p.has(e);button(c,mx,my,left+(i%cols)*(bw+6),top+(i/cols)*27,bw,23,(enabled?"✓ ":"")+e.label,enabled,true,()->{p.toggle(e);previewStart=System.currentTimeMillis();});}
        int row=top+((effects.length+cols-1)/cols)*27+9;
        label(c,"Кадр: "+p.intervalMs+" мс • меньше = быстрее",left,row,MUTED);
        btn(c,mx,my,left,row+15,54,"−50",()->p.intervalMs=Math.max(150,p.intervalMs-50));
        btn(c,mx,my,left+62,row+15,54,"+50",()->p.intervalMs=Math.min(3000,p.intervalMs+50));
        label(c,"Пауза печати: "+p.pauseFrames+" кадров",left+132,row+21,MUTED);
        btn(c,mx,my,left,row+43,54,"Пауза −",()->p.pauseFrames=Math.max(0,p.pauseFrames-1));
        btn(c,mx,my,left+62,row+43,54,"Пауза +",()->p.pauseFrames=Math.min(30,p.pauseFrames+1));
        button(c,mx,my,left+132,row+43,80,22,"Жирный",p.bold,true,()->p.bold=!p.bold);
        button(c,mx,my,left+220,row+43,80,22,"Курсив",p.italic,true,()->p.italic=!p.italic);
        int cw=Math.min(115,(w-60)/3);
        for(var cursor:TabStyle.Cursor.values())button(c,mx,my,left+cursor.ordinal()*(cw+5),row+74,cw,22,cursor.label,p.cursor==cursor,true,()->{p.cursor=cursor;previewStart=System.currentTimeMillis();});
        label(c,"Курсор виден только с эффектом печати и входит в лимит.",left,row+104,MUTED);
        btn(c,mx,my,left,row+120,146,"Настроить рамки…",()->client.setScreen(new TextInputScreen(this,"Рамки: левая|правая;следующая|пара. Пробелы сохраняются. Пример: [ | ];> | <;< | >",p.borderPattern,240,value->{p.borderPattern=value;previewStart=System.currentTimeMillis();})));
        btn(c,mx,my,left+154,row+120,96,"[ ] → > < → < >",()->p.borderPattern="[|];>|<;<|>");
        label(c,"Рамки меняются каждый кадр. Переливание и мигание затрагивают всё.",left,row+153,MUTED);
        label(c,"Цвет и регистр: конфликтующий вариант заменяется. Остальные складываются.",left,row+166,MUTED);
    }
    private void drawSequence(DrawContext c,int mx,int my){
        int left=x+24,top=contentTop()+8-scroll,bw=Math.min(104,(w-96)/5);var all=root().sequence();
        label(c,"ЦИКЛ • "+all.size()+" / 16 • последний шаг → первый",left,top,GOLD);
        button(c,mx,my,left,top+17,bw,22,"+ Новый",false,all.size()<16,()->addStep(false));
        button(c,mx,my,left+bw+6,top+17,bw,22,"Копия",false,all.size()<16,()->addStep(true));
        button(c,mx,my,left+2*(bw+6),top+17,bw,22,"↑",false,selectedStep>0,()->moveStep(-1));
        button(c,mx,my,left+3*(bw+6),top+17,bw,22,"↓",false,selectedStep<all.size()-1,()->moveStep(1));
        button(c,mx,my,left+4*(bw+6),top+17,bw,22,"Удалить",false,all.size()>1,this::deleteStep);
        int row=top+46;
        for(int i=0;i<all.size();i++){
            int index=i;var step=all.get(i);String title=(i+1)+". "+(step.text.isEmpty()?"Пустой текст":TabStyle.plain(step.text));
            button(c,mx,my,left,row+i*36,w-48,32,"",i==selectedStep,true,()->selectStep(index));
            c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(title,w-68),left+8,row+i*36+4,i==selectedStep?GOLD:WHITE);
            String details=(step.has(TabStyle.Effect.TYPEWRITER)?"Печать → стирание":step.durationFrames+" кадров")+" • "+step.intervalMs+" мс • эффектов: "+step.selectedEffects().size();
            c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(details,w-68),left+8,row+i*36+18,MUTED);
        }
        int bottom=row+all.size()*36+7;var p=profile();
        label(c,"Выбранный шаг: "+(p.has(TabStyle.Effect.TYPEWRITER)?"до полного стирания":p.durationFrames+" кадров"),left,bottom,MUTED);
        btn(c,mx,my,left,bottom+15,54,"−5",()->p.durationFrames=Math.max(1,p.durationFrames-5));
        btn(c,mx,my,left+60,bottom+15,54,"+5",()->p.durationFrames=Math.min(600,p.durationFrames+5));
        label(c,"Текст, цвета и эффекты — для выбранного шага. Применяется весь цикл.",left,bottom+45,MUTED);
    }
    private void drawFonts(DrawContext c,int mx,int my){
        int left=x+24,top=contentTop()+10-scroll,cols=w<400?1:2,bw=(w-54-(cols-1)*8)/cols;
        label(c,"ШРИФТЫ • "+profile().font.label+" • для текущего шага",left,top,GOLD);
        label(c,"Жирный и курсив работают с русскими и английскими буквами.",left,top+15,MUTED);
        label(c,"Unicode-стили меняют латиницу; остальные буквы сохраняются.",left,top+28,MUTED);
        label(c,"Образец ниже и общий предпросмотр показывают результат.",left,top+41,MUTED);
        var fonts=TabFont.values();
        for(int i=0;i<fonts.length;i++){
            var font=fonts[i];int bx=left+(i%cols)*(bw+8),by=top+60+(i/cols)*54;
            button(c,mx,my,bx,by,bw,48,"",profile().font==font,true,()->{profile().font=font;previewStart=System.currentTimeMillis();});
            c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(font.label,bw-16),bx+8,by+7,profile().font==font?GOLD:WHITE);
            String sample=TabStyle.plain(profile().text);if(sample.isBlank())sample="Example пример";
            Text example=Text.literal(font.transform(sample)).styled(style->style.withBold(font.bold).withItalic(font.italic).withColor(0x75E1D2));
            c.enableScissor(bx+7,by+23,bx+bw-7,by+42);c.drawTextWithShadow(textRenderer,example,bx+8,by+27,WHITE);c.disableScissor();
        }
    }
    private void drawPreview(DrawContext c){
        int py=y+h-125;if(!compact()){c.fill(x+18,py,x+w-18,py+54,0xFF292929);label(c,"ПРЕДПРОСМОТР • цикл • шаг "+(TabStyle.position(root(),TabStyle.previewFrame(root(),System.currentTimeMillis()-previewStart)).index()+1),x+28,py+7,GOLD);}
        String nick=client.player==null?"Player":client.player.getName().getString();
        MutableText line=Text.empty();Text prefix=styled(settings.prefix),suffix=styled(settings.suffix);
        if(!prefix.getString().isEmpty())line.append(prefix).append(Text.literal(" "));
        line.append(Text.literal(nick).withColor(0xAAAAAA));
        if(!suffix.getString().isEmpty())line.append(Text.literal(" ")).append(suffix);
        int px=compact()?x+(tiny()?118:18):x+28,fy=compact()?y+(tiny()?14:29):py+23;
        c.enableScissor(px,fy-1,compact()?x+w-90:x+w-26,fy+12);c.drawTextWithShadow(textRenderer,line,px,fy,WHITE);c.disableScissor();
        if(!compact())label(c,target==TabStyle.Target.PREFIX?"В конец префикса автоматически добавляется &7.":"Коды &a, &#RRGGBB, &x&R&R&G&G&B&B не входят в лимит.",x+28,py+42,MUTED);
    }
    private Text styled(TabStyle.Profile p){
        long f=!p.animated()?0:TabStyle.previewFrame(p,System.currentTimeMillis()-previewStart);
        return styled(p,f);
    }
    private Text styled(TabStyle.Profile p,long frame){
        MutableText result=Text.empty();
        for(var g:TabStyle.frame(p,frame))result.append(Text.literal(g.text()).styled(s->s.withColor(g.color()).withBold(g.bold()).withItalic(g.italic()).withUnderline(g.underline()).withStrikethrough(g.strike()).withObfuscated(g.obfuscated())));
        return result;
    }
    private void drawSymbols(DrawContext c,int mx,int my,float delta){
        int mw=Math.min(620,w-20),mh=h-20,l=x+(w-mw)/2,t=y+10;
        c.fill(l,t,l+mw,t+mh,0xFF202020);StudioUi.outline(c,l,t,mw,mh,GOLD);
        label(c,"СИМВОЛЫ • нажмите, чтобы вставить в текст",l+14,t+14,GOLD);
        btn(c,mx,my,l+mw-76,t+8,62,"Закрыть",this::closeModal);
        search.setX(l+14);search.setY(t+39);search.setWidth(mw-28);search.render(c,mx,my,delta);
        String[] names={"Все","Сердца","Звёзды","Лица","Рамки"},queries={"","сердце","звезда","face","рамка"};
        int catW=(mw-36)/5;
        for(int k=0;k<names.length;k++){final String query=queries[k];button(c,mx,my,l+14+k*(catW+2),t+66,catW,19,names[k],symbolQuery.equals(query),true,()->search.setText(query));}
        boolean faces=symbolQuery.matches("(?iu).*(face|kaomoji|лиц|морд|каомодзи).*" );int cellW=faces?108:36;
        var list=TabSymbols.search(symbolQuery);int cols=Math.max(1,(mw-28)/cellW),rows=Math.max(1,(mh-166)/36),capacity=cols*rows;
        int pages=Math.max(1,(list.size()+capacity-1)/capacity);symbolPage=Math.clamp(symbolPage,0,pages-1);String hover="";
        for(int i=0;i<capacity&&symbolPage*capacity+i<list.size();i++){
            var symbol=list.get(symbolPage*capacity+i);int bx=l+14+i%cols*cellW,by=t+92+i/cols*36;
            button(c,mx,my,bx,by,cellW-5,31,"",false,true,()->{input.write(symbol.glyph());});
            float scale=Math.min(1.7f,(cellW-9f)/Math.max(1,textRenderer.getWidth(symbol.glyph())));
            c.getMatrices().pushMatrix();c.getMatrices().translate(bx+(cellW-5)/2f,by+15-4*scale);c.getMatrices().scale(scale,scale);
            c.drawCenteredTextWithShadow(textRenderer,symbol.glyph(),0,0,inside(mx,my,bx,by,cellW-5,31)?GOLD:WHITE);c.getMatrices().popMatrix();
            if(inside(mx,my,bx,by,cellW-5,31))hover=symbol.glyph()+" • "+symbol.names();
        }
        if(list.isEmpty())label(c,"Совпадений нет. Попробуйте heart, star, меч, стрелка…",l+14,t+79,MUTED);
        c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(hover.isEmpty()?"Найдено: "+list.size()+" • значки зависят от шрифта игры":hover,mw-28),l+14,t+mh-55,MUTED);
        btn(c,mx,my,l+14,t+mh-32,54,"←",()->symbolPage=Math.max(0,symbolPage-1));
        c.drawCenteredTextWithShadow(textRenderer,"Страница "+(symbolPage+1)+" / "+pages,l+mw/2,t+mh-25,GOLD);
        btn(c,mx,my,l+mw-68,t+mh-32,54,"→",()->symbolPage=Math.min(pages-1,symbolPage+1));
    }
    private long guideStarted=System.currentTimeMillis();
    private void guideStep(int index){guideScroll=Math.clamp(index,0,TabStyleGuide.PAGES.size()-1);guideStarted=System.currentTimeMillis();}
    private void drawGuide(DrawContext c,int mx,int my){
        int mw=w-20,mh=h-20,l=x+10,t=y+10;
        c.fill(l,t,l+mw,t+mh,0xFF171D25);StudioUi.outline(c,l,t,mw,mh,GOLD);
        label(c,"TAB STUDIO • ЖИВОЙ ГАЙД",l+14,t+14,GOLD);
        btn(c,mx,my,l+mw-76,t+8,62,"Закрыть",this::closeModal);
        var pages=TabStyleGuide.PAGES;guideScroll=Math.clamp(guideScroll,0,pages.size()-1);var page=pages.get(guideScroll);
        int nav=mw>620?166:0,bodyX=l+14+nav,bodyW=mw-28-nav;
        if(nav>0){
            int rows=Math.max(1,(mh-88)/21),first=Math.clamp(guideScroll-rows/2,0,Math.max(0,pages.size()-rows));
            for(int i=first;i<Math.min(pages.size(),first+rows);i++){final int index=i;
                button(c,mx,my,l+12,t+48+(i-first)*21,148,19,(i+1)+". "+pages.get(i).title(),guideScroll==i,true,()->guideStep(index));}
        }
        c.drawTextWithShadow(textRenderer,textRenderer.trimToWidth(page.title(),bodyW),bodyX,t+49,WHITE);
        c.fill(bodyX,t+68,bodyX+bodyW,t+116,0xFF243440);
        c.drawTextWithShadow(textRenderer,"ПРИМЕР • без отправки команд",bodyX+10,t+75,0xFF75E1D2);
        long elapsed=System.currentTimeMillis()-guideStarted;
        MutableText line=Text.empty();boolean cleared=page.clear()&&elapsed>=2200;
        if(!cleared&&!page.prefix().text.isEmpty())line.append(styled(page.prefix(),TabStyle.previewFrame(page.prefix(),elapsed))).append(" ");
        line.append(Text.literal("SpeeDose").withColor(0xAAAAAA));
        if(!cleared&&!page.suffix().text.isEmpty())line.append(" ").append(styled(page.suffix(),TabStyle.previewFrame(page.suffix(),elapsed)));
        c.enableScissor(bodyX+8,t+90,bodyX+bodyW-8,t+113);
        c.getMatrices().pushMatrix();c.getMatrices().translate(bodyX+12,t+94);float scale=bodyW<360?1.25f:1.75f;c.getMatrices().scale(scale,scale);
        c.drawTextWithShadow(textRenderer,line,0,0,WHITE);c.getMatrices().popMatrix();c.disableScissor();
        int ty=t+126;
        c.enableScissor(bodyX,t+120,bodyX+bodyW,t+mh-43);
        for(var part:textRenderer.wrapLines(Text.literal(page.settings()).withColor(0xFFD6A935),bodyW-8)){c.drawTextWithShadow(textRenderer,part,bodyX,ty,GOLD);ty+=11;}
        ty+=10;
        for(var part:textRenderer.wrapLines(Text.literal(page.description()),bodyW-8)){c.drawTextWithShadow(textRenderer,part,bodyX,ty,WHITE);ty+=12;}
        c.disableScissor();
        button(c,mx,my,l+14,t+mh-32,76,22,"← Назад",false,guideScroll>0,()->guideStep(guideScroll-1));
        c.drawCenteredTextWithShadow(textRenderer,(guideScroll+1)+" / "+pages.size()+" • колёсико / ← →",l+mw/2,t+mh-25,MUTED);
        button(c,mx,my,l+mw-100,t+mh-32,86,22,"Далее →",false,guideScroll<pages.size()-1,()->guideStep(guideScroll+1));
    }
    private static boolean inside(double mx,double my,int bx,int by,int bw,int bh){return mx>=bx&&mx<bx+bw&&my>=by&&my<by+bh;}
    @Override public boolean mouseClicked(Click click,boolean doubled){
        if(click.button()==0)for(Hit hit:new ArrayList<>(hits))if(inside(click.x(),click.y(),hit.x,hit.y,hit.w,hit.h)){hit.action.run();return true;}
        if(modal==2)return true;
        return super.mouseClicked(click,doubled);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(modal==2){guideStep(guideScroll-(int)Math.signum(vertical));return true;}
        if(modal==1)return true;
        if(inside(mx,my,x+12,contentTop(),w-24,contentBottom()-contentTop())){scroll=Math.clamp(scroll-(int)(vertical*24),0,Math.max(0,contentHeight()-(contentBottom()-contentTop())));return true;}
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    @Override public boolean keyPressed(KeyInput key){
        if(modal==2&&(key.key()==GLFW.GLFW_KEY_LEFT||key.key()==GLFW.GLFW_KEY_RIGHT)){guideStep(guideScroll+(key.key()==GLFW.GLFW_KEY_RIGHT?1:-1));return true;}
        if(key.key()==GLFW.GLFW_KEY_ESCAPE&&modal!=0){closeModal();return true;}return super.keyPressed(key);
    }
}
