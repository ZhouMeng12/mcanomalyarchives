package net.mcreator.mcanomalyarchives.client.dialogue;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.mcreator.mcanomalyarchives.dialogue.DialogueText;
import net.mcreator.mcanomalyarchives.network.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** One persistent screen for text, questions and answers; ordinary greetings never open it. */
@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class ConversationScreen extends Screen {
    private DialogueFramePacket frame;
    private final List<String> history=new ArrayList<>();
    private final Set<Integer> keys=new HashSet<>();
    private List<String> pages=List.of("");private DialogueText typewriter=new DialogueText("");
    private int page, selected, choiceOffset, historyOffset;
    private long appeared, pageStart, completeAt, requestedAt;
    private boolean revealed, waiting, closing, auto, fast, historyOpen, wasRead, recorded, ctrlLatch;
    private int panelX,panelY,panelW,panelH;
    private boolean controlsExpanded;
    private final List<Button> controls=new ArrayList<>();
    private Button menu;

    /** Text-only controls keep vanilla focus/narration without its stone button texture. */
    private static final class TextControl extends Button {
        TextControl(int x,int y,int width,String label,OnPress action){
            super(x,y,width,16,Component.literal(label),action,DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partial){
            var font=Minecraft.getInstance().font;
            boolean highlighted=isHoveredOrFocused();
            if(highlighted)g.fill(getX()+2,getY(),getX()+getWidth()-2,getY()+height,0x24eee7fa);
            g.drawCenteredString(font,getMessage(),getX()+getWidth()/2,getY()+4,highlighted?0xfffaf5ff:0xffbbb7ca);
        }
    }
    private int cameraTicks;private float cameraYaw,cameraPitch;
    private static final Map<Integer,UUID> bubbleSessions=new HashMap<>();
    private ConversationScreen(DialogueFramePacket frame){super(Component.literal("交谈"));this.frame=frame;appeared=Util.getMillis();}
    public static void receive(DialogueFramePacket p){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        if(p.mode()==6){
            if(mc.screen instanceof ConversationScreen s && s.frame.session().equals(p.session())){
                s.waiting=true;
                try{s.requestedAt=Util.getMillis()+Math.max(0,Long.parseLong(p.text()))*50L;}catch(NumberFormatException ignored){s.requestedAt=Util.getMillis();}
            }
            return;
        }
        if(p.mode()>=3){
            if(p.mode()==3){bubbleSessions.put(p.actor(),p.session());DialogueClientState.showBubble(new DialogueBubblePacket(
                    p.actor(),p.speaker(),p.text(),p.image(),Math.max(100,p.text().codePointCount(0,p.text().length())*4+100),0xffeee8da));}
            else if(p.session().equals(bubbleSessions.get(p.actor()))){
                if(p.mode()==4)DialogueClientState.reveal(p.actor());
                if(p.mode()==5){DialogueClientState.clearBubble(p.actor());bubbleSessions.remove(p.actor());}
            }
            return;
        }
        if(p.mode()==0){if(mc.screen instanceof ConversationScreen s && s.frame.session().equals(p.session())){s.closing=true;mc.setScreen(null);}return;}
        if(mc.screen instanceof ConversationScreen s && s.frame.session().equals(p.session())){
            if(p.revision()<=s.frame.revision())return;s.frame=p;s.prepare();
        }else{
            ConversationScreen s=new ConversationScreen(p);mc.setScreen(s);s.prepare();
            if(ConversationSettings.camera){s.cameraTicks=6;s.cameraYaw=mc.player.getYRot();s.cameraPitch=mc.player.getXRot();}
        }
    }
    private void prepare(){
        ConversationSettings.load();page=0;selected=0;choiceOffset=0;waiting=false;recorded=false;historyOpen=false;
        wasRead=ConversationSettings.seen(frame.readKey());
        if(frame.mode()==2){auto=false;fast=false;ctrlLatch=true;}
        paginate();startPage();refreshControls();
    }
    private void paginate(){
        var lines=font.getSplitter().splitLines(frame.text(),Math.max(80,panelW-32),Style.EMPTY);
        List<String> result=new ArrayList<>();
        for(int i=0;i<lines.size();i+=3){StringJoiner join=new StringJoiner("\n");for(int j=i;j<Math.min(i+3,lines.size());j++)join.add(lines.get(j).getString());result.add(join.toString());}
        pages=result.isEmpty()?List.of(""):result;
        page=Math.min(page,pages.size()-1);
    }
    private void startPage(){typewriter=new DialogueText(pages.get(page));pageStart=Util.getMillis();completeAt=0;revealed=false;}
    @Override protected void init(){
        panelW=Math.min(width-24,Math.max(240,(int)(width*.82)));
        panelH=Math.min(height-32,Math.max(94,Math.min(112,(int)(height*.24))));
        panelX=(width-panelW)/2;panelY=height-panelH-14;
        controls.clear();
        String[] names={"自动","快进","记录","字速","镜头","结束"};int bw=(panelW-54)/6;
        for(int i=0;i<names.length;i++){
            int action=i;Button button=new TextControl(panelX+10+i*bw,panelY+panelH-21,bw,names[i],b->control(action));
            controls.add(addRenderableWidget(button));
        }
        menu=addRenderableWidget(new TextControl(panelX+panelW-38,panelY+panelH-21,30,"菜单",b->toggleControls()));
        refreshControls();
        paginate();typewriter=new DialogueText(pages.get(page));
    }
    private void toggleControls(){controlsExpanded=!controlsExpanded;refreshControls();}
    private void refreshControls(){
        for(Button button:controls)button.visible=controlsExpanded;
        if(menu!=null)menu.setMessage(Component.literal(controlsExpanded?"收起":"菜单"));
        if(controls.size()==6){
            controls.get(0).setMessage(Component.literal(auto?"自动·开":"自动"));
            controls.get(1).setMessage(Component.literal(fast?"快进·开":"快进"));
            controls.get(2).setMessage(Component.literal(historyOpen?"返回":"记录"));
            controls.get(3).setMessage(Component.literal(ConversationSettings.speed==0?"瞬显":ConversationSettings.speed==48?"字速·快":"字速"));
            controls.get(4).setMessage(Component.literal(ConversationSettings.camera?"镜头·开":"镜头·关"));
        }
    }
    private void control(int action){switch(action){
        case 0->{auto=!auto;fast=false;}
        case 1->{fast=!fast;auto=false;}
        case 2->{historyOpen=!historyOpen;auto=false;fast=false;historyOffset=0;}
        case 3->{ConversationSettings.speed=ConversationSettings.speed==24?48:ConversationSettings.speed==48?0:24;ConversationSettings.save();}
        case 4->{ConversationSettings.camera=!ConversationSettings.camera;ConversationSettings.save();}
        case 5->onClose();
    }refreshControls();}
    private boolean full(){return revealed || ConversationSettings.speed==0 || typewriter.countAt(Util.getMillis()-pageStart,ConversationSettings.speed)>=typewriter.length();}
    private boolean choicesReady(){return frame.mode()==2 && page==pages.size()-1 && full() && completeAt>0 && Util.getMillis()-completeAt>=220 && !waiting;}
    private void advance(){
        if(waiting || historyOpen)return;
        if(!full()){revealed=true;return;}
        if(page<pages.size()-1){page++;startPage();return;}
        if(frame.mode()==2)return;
        request(-1);
    }
    private void request(int choice){
        if(waiting)return;waiting=true;requestedAt=Util.getMillis();
        if(choice>=0){history.add("你："+frame.options().get(choice));auto=false;fast=false;}
        PacketDistributor.sendToServer(new DialogueInputPacket(frame.session(),frame.revision(),choice,false));
    }
    @Override public void tick(){
        if(minecraft==null || minecraft.player==null || minecraft.level==null)return;
        if(!minecraft.player.isAlive()){onClose();return;}
        var actor=minecraft.level.getEntity(frame.actor());
        if(actor==null || !actor.isAlive() || minecraft.player.distanceToSqr(actor)>64){onClose();return;}
        if(cameraTicks>0 && actor!=null && ConversationSettings.camera){
            var delta=actor.getEyePosition().subtract(minecraft.player.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(delta.z,delta.x))-90;
            float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
            float f=(7-cameraTicks--)/6f;
            minecraft.player.setYRot(cameraYaw+Mth.clamp(Mth.wrapDegrees(yaw-cameraYaw),-18,18)*f);
            minecraft.player.setXRot(cameraPitch+Mth.clamp(pitch-cameraPitch,-12,12)*f);
        }
        if(!hasControlDown())ctrlLatch=false;
        if(full() && completeAt==0)completeAt=Util.getMillis();
        if(full() && page==pages.size()-1 && !recorded){
            recorded=true;history.add(frame.speaker()+"："+frame.text());if(history.size()>200)history.remove(0);
            if(frame.mode()==1)ConversationSettings.mark(frame.readKey());
        }
        if(waiting){if(Util.getMillis()-requestedAt>15000)onClose();return;}
        if(historyOpen || frame.mode()!=1)return;
        boolean skipping=(fast || hasControlDown()&&!ctrlLatch) && (wasRead || ConversationSettings.unread);
        if(skipping){if(!full())revealed=true;else if(completeAt>0 && Util.getMillis()-completeAt>180)advance();}
        else if(auto && full() && completeAt>0 && Util.getMillis()-completeAt>900+typewriter.length()*40L)advance();
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partial){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        float fade=Math.min(1,(Util.getMillis()-appeared)/220f);
        int right=panelX+panelW,bottom=panelY+panelH;
        // Translucent ink/lilac glass: the world remains visible beneath the dialogue.
        g.fillGradient(panelX,panelY,right,bottom,((int)(105*fade)<<24)|0x181923,((int)(160*fade)<<24)|0x252331);
        int border=((int)(90*fade)<<24)|0xddd4eb;
        g.fill(panelX,panelY,right,panelY+1,border);
        g.fill(panelX,bottom-1,right,bottom,border);
        g.fill(panelX,panelY,panelX+1,bottom,border);
        g.fill(right-1,panelY,right,bottom,border);
        int nameWidth=Math.min(panelW-44,font.width(frame.speaker())+22);
        g.fill(panelX+12,panelY-12,panelX+12+nameWidth,panelY+7,((int)(165*fade)<<24)|0x272533);
        g.drawString(font,font.plainSubstrByWidth(frame.speaker(),nameWidth-16),panelX+20,panelY-6,0xfff0e6f7);
        var picture=DialogueClientState.parseImage(frame.image());
        if(picture!=null)g.blit(picture,right-28,panelY+4,0,0,16,16,16,16);
        if(historyOpen){renderHistory(g);}
        else {
            String visible=full()?pages.get(page):typewriter.prefix(typewriter.countAt(Util.getMillis()-pageStart,ConversationSettings.speed));
            int y=panelY+22;for(String line:visible.split("\n",-1)){g.drawString(font,line,panelX+16,y,0xfff2edf4);y+=14;}
            if(!controlsExpanded){
                String hint=waiting?"…":frame.mode()==2?"选择回答":full()?"继续 ▸":"点击补全";
                g.drawString(font,hint,right-font.width(hint)-48,bottom-16,0xffbdb7cb);
                if(auto || fast)g.drawString(font,auto?"自动":"快进",panelX+16,bottom-16,0xffcec2de);
            }
            if(choicesReady())renderChoices(g,mouseX,mouseY);
        }
        super.render(g,mouseX,mouseY,partial);
        if(controlsExpanded && menu.isHoveredOrFocused())
            g.renderTooltip(font,Component.literal("Ctrl 快进 · U 切换未读快进（"+(ConversationSettings.unread?"开":"关")+"） · Esc 返回"),mouseX,mouseY);
    }
    private int optionHeight(int i){return Math.max(24,font.split(Component.literal(frame.options().get(i)),panelW-40).size()*11+10);}
    private int optionsHeight(){int h=0;for(int i=0;i<frame.options().size();i++)h+=optionHeight(i)+4;return h;}
    private int choiceBottom(){return panelY-18;}
    private int maxChoiceScroll(){return Math.max(0,optionsHeight()-(choiceBottom()-12));}
    private int optionsTop(){return Math.max(12,choiceBottom()-optionsHeight())-choiceOffset;}
    private void showSelected(){
        int y=optionsTop();for(int i=0;i<selected;i++)y+=optionHeight(i)+4;
        if(y<12)choiceOffset-=12-y;
        else if(y+optionHeight(selected)>choiceBottom())choiceOffset+=y+optionHeight(selected)-choiceBottom();
        choiceOffset=Mth.clamp(choiceOffset,0,maxChoiceScroll());
    }
    private void renderChoices(GuiGraphics g,int mouseX,int mouseY){
        int y=optionsTop();float fade=Math.min(1,(Util.getMillis()-completeAt-220)/180f);
        g.enableScissor(panelX,12,panelX+panelW,choiceBottom());
        for(int i=0;i<frame.options().size();i++){
            int h=optionHeight(i);boolean hover=mouseX>=panelX && mouseX<panelX+panelW && mouseY>=Math.max(12,y) && mouseY<Math.min(choiceBottom(),y+h);
            int color=((int)((i==selected || hover?170:120)*fade)<<24)|(i==selected || hover?0x494153:0x262330);
            g.fill(panelX,y,panelX+panelW,y+h,color);g.fill(panelX,y,panelX+1,y+h,((int)(140*fade)<<24)|0xd9cbe6);
            int ty=y+5;for(var line:font.split(Component.literal(frame.options().get(i)),panelW-40)){if(fade>.05f)g.drawString(font,line,panelX+14,ty,((int)(255*fade)<<24)|0xf3ebdc);ty+=11;}y+=h+4;
        }
        g.disableScissor();
        if(maxChoiceScroll()>0)g.drawString(font,"滚轮翻阅回答",panelX+panelW-80,2,0xffdfd2ed);
    }
    private void renderHistory(GuiGraphics g){
        int top=16,bottom=panelY-15;g.fill(panelX,top,panelX+panelW,bottom,0xc0262330);
        int y=bottom-15;for(int i=history.size()-1-historyOffset;i>=0 && y>top+12;i--){
            var lines=font.split(Component.literal(history.get(i)),panelW-24);y-=lines.size()*12+8;
            if(y<top+8)break;int ly=y;for(var line:lines){g.drawString(font,line,panelX+12,ly,0xffeee8da);ly+=12;}
        }
        g.drawString(font,"对话记录 · 滚轮翻阅 · Esc 返回",panelX+12,panelY+28,0xffeee8da);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(super.mouseClicked(x,y,button))return true;if(button!=0)return true;
        if(historyOpen)return true;
        if(choicesReady()){
            int top=optionsTop();for(int i=0;i<frame.options().size();i++){
                int h=optionHeight(i);if(x>=panelX && x<panelX+panelW && y>=Math.max(12,top) && y<Math.min(choiceBottom(),top+h)){request(i);return true;}top+=h+4;
            }
            return true;
        }
        advance();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(!keys.add(key))return true;
        if(key==256){if(historyOpen){historyOpen=false;refreshControls();}else if(controlsExpanded)toggleControls();else onClose();return true;}
        if(historyOpen)return true;
        if(key==85){ConversationSettings.unread=!ConversationSettings.unread;ConversationSettings.save();return true;}
        if(key==265 || key==264){if(choicesReady()){
            selected=Math.floorMod(selected+(key==265?-1:1),frame.options().size());
            showSelected();}return true;}
        if(key==32 || key==257 || key==335){if(choicesReady() && key!=32)request(selected);else advance();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean keyReleased(int key,int scan,int mods){keys.remove(key);return super.keyReleased(key,scan,mods);}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(historyOpen)historyOffset=Mth.clamp(historyOffset+(dy>0?1:-1),0,Math.max(0,history.size()-1));
        else if(choicesReady())choiceOffset=Mth.clamp(choiceOffset+(dy>0?-20:20),0,maxChoiceScroll());return true;
    }
    @Override public void onClose(){cancel();super.onClose();}
    private void cancel(){if(!closing){closing=true;PacketDistributor.sendToServer(new DialogueInputPacket(frame.session(),frame.revision(),-1,true));}ConversationSettings.save();}
    @Override public void removed(){cancel();}
    private static boolean useHeld;
    @SubscribeEvent public static void use(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e){
        if(!e.isUseItem())return;
        if(useHeld && !bubbleSessions.isEmpty()){e.setCanceled(true);e.setSwingHand(false);}
        useHeld=true;
    }
    @SubscribeEvent public static void clientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e){
        if(!Minecraft.getInstance().options.keyUse.isDown())useHeld=false;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        ConversationSettings.save();ConversationSettings.reset();useHeld=false;bubbleSessions.clear();DialogueClientState.clearAll();
    }
}
