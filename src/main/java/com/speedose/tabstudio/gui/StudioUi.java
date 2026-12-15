package com.speedose.tabstudio.gui;
import net.minecraft.client.gui.DrawContext;
final class StudioUi {
    private StudioUi(){}
    static void fillBox(DrawContext c,int x,int y,int w,int h,int color){c.fill(x,y,x+w,y+h,color);}
    static void outline(DrawContext c,int x,int y,int w,int h,int color){c.fill(x,y,x+w,y+1,color);c.fill(x,y+h-1,x+w,y+h,color);c.fill(x,y,x+1,y+h,color);c.fill(x+w-1,y,x+w,y+h,color);}
}
