package net.mcreator.mcanomalyarchives.client.render;

import net.mcreator.mcanomalyarchives.events.AddictionClientHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.mcreator.mcanomalyarchives.anomaly.poppy.PoppyScareSequence;

/** Two hard cuts: a crooked toothed flower, then overlapping full-screen warning signs. */
public final class PoppyScareOverlay {
    private static final ResourceLocation MOUTH = ResourceLocation.fromNamespaceAndPath("mcanomalyarchives", "textures/gui/poppy_scare_reference.png");
    private PoppyScareOverlay() {}
    public static void render(GuiGraphics g) {
        Minecraft mc=Minecraft.getInstance();
        if(!AddictionClientHandler.shouldRender() || mc.isPaused() || AddictionClientHandler.cloud())return;
        int w=g.guiWidth(),h=g.guiHeight();
        float jump=AddictionClientHandler.scare();
        var stage=PoppyScareSequence.stage(jump);
        if(stage==PoppyScareSequence.Stage.NONE)return;
        // Fixed framing and a hard warning cut; never zoom the jumpscare toward the viewer.
        float cover=Math.max(w/1280f,h/720f),ox=(w-1280*cover)*.5f,oy=(h-720*cover)*.5f;
        g.pose().pushPose();
        try {
            g.pose().translate(0,0,800);
            g.blit(MOUTH,(int)Math.floor(ox),(int)Math.floor(oy),
                    (int)Math.ceil(1280*cover),(int)Math.ceil(720*cover),0f,0f,1,1,1,1);
            for(var card:PoppyScareSequence.visibleCards(jump))
                warning(g,ox+card.x()*cover,oy+card.y()*cover,card.size()*cover);
            if(jump>.94f)g.fill(0,0,w,h,Math.min(245,(int)((jump-.94f)/.06f*245))<<24);
        } finally { g.pose().popPose(); }
    }
    private static void warning(GuiGraphics g,float x,float y,float size) {
        rect(g,x,y,size,0,0,1,1,0xff000000);
        rect(g,x,y,size,.10f,.10f,.90f,.90f,0xfff4e900);
        rect(g,x,y,size,.425f,.205f,.605f,.605f,0xff000000);
        rect(g,x,y,size,.425f,.695f,.605f,.865f,0xff000000);
    }
    private static void rect(GuiGraphics g,float x,float y,float size,float left,float top,float right,float bottom,int color) {
        g.fill(Math.round(x+left*size),Math.round(y+top*size),Math.round(x+right*size),Math.round(y+bottom*size),color);
    }
}
