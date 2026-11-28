package net.mcreator.mcanomalyarchives.client;

import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import net.mcreator.mcanomalyarchives.McanomalyarchivesModPlayerAnimationAPI;
import net.mcreator.mcanomalyarchives.mixin.CameraAccessor;
import net.mcreator.mcanomalyarchives.sanity.PlayerSanity;
import net.mcreator.mcanomalyarchives.client.SanityScreenEffects;


public class SanityClientHandler {

    private static volatile int cachedSanity = PlayerSanity.MAX_SANITY;
    public static int emotion=0, emotionStrength=35, recovery=4;
    public static void updateMental(int mood,int strength,int state) {
        emotion=net.mcreator.mcanomalyarchives.sanity.MentalRules.mood(mood);
        emotionStrength=Math.clamp(strength,0,100);recovery=Math.clamp(state,0,4);
    }
    

    public static void init() {
        if (FMLEnvironment.dist.isClient()) {
            NeoForge.EVENT_BUS.register(new SanityClientHandler());
        }
    }

    public static int getCachedSanity() {
        return cachedSanity;
    }

    public static void updateCachedSanity(int sanity) {
        cachedSanity = sanity;
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        cachedSanity = PlayerSanity.MAX_SANITY;
        updateMental(0,35,4);SanityScreenEffects.reset();
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        // 相机安全网：无动画播放时若相机被错误 detach（渲染异常泄漏），强制复位
        if (!player.isSpectator() && McanomalyarchivesModPlayerAnimationAPI.animations.isEmpty()
                && mc.gameRenderer.getMainCamera().isDetached()) {
            ((CameraAccessor) (Object) mc.gameRenderer.getMainCamera()).setDetached(false);
        }

        boolean wearingDetector = SanityMonitorDetector.isWearingSanityMonitor(player);
        SanityScreenEffects.update(cachedSanity, mc, player, wearingDetector);
    }

    @SubscribeEvent
    public void onRenderGuiPre(RenderGuiEvent.Pre event) {
        var mc=Minecraft.getInstance();
        if(mc.player==null||!mc.player.isAlive()||mc.player.isCreative()||mc.player.isSpectator()||mc.screen!=null)return;
        var gui=event.getGuiGraphics();int w=gui.guiWidth(),h=gui.guiHeight();
        // Short peripheral pulse only: the central image and subsequent HUD remain readable.
        float strength=SunshyVisionClient.active()?0:SanityScreenEffects.vignetteStrength;
        int width=Math.max(1,w/12);
        for(int i=0;i<width;i++){
            int alpha=(int)(strength*45*(1f-(float)i/width));
            gui.fill(i,0,i+1,h,alpha<<24);gui.fill(w-i-1,0,w-i,h,alpha<<24);
        }
        // Tears are specific to sadness; never turn other low-sanity states into crying.
        if(emotion==2&&emotionStrength>=35){
            float time=(mc.player.tickCount+mc.getTimer().getGameTimeDeltaPartialTick(false));
            for(int i=0;i<2;i++){
                int y=(int)((time+i*62)%140/140f*(h+50))-50;
                int x=i==0?w/18:w-w/18;
                gui.fillGradient(x,y,x+2,y+35,0x006ca8b5,((int)(emotionStrength*.65f)<<24)|0xb7d4dc);
            }
        }
    }
}
