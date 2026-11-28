package net.mcreator.mcanomalyarchives.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reverse the entire localized announcement, only for the negative record. */
@Mixin(Gui.class)
public abstract class NegativeDiscNowPlayingMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract void setOverlayMessage(Component message, boolean animateColor);

    @Inject(method = "setNowPlaying", at = @At("HEAD"), cancellable = true)
    private void negativeDisc$reverseAnnouncement(Component song, CallbackInfo ci) {
        if (!(song.getContents() instanceof TranslatableContents text)
                || !text.getKey().equals("jukebox_song.mcanomalyarchives.negative_cat")) return;
        String normal = Component.translatable("record.nowPlaying", Component.literal("C418-cat")).getString();
        Component reversed = Component.literal(new StringBuilder(normal).reverse().toString());
        setOverlayMessage(reversed, true);
        minecraft.getNarrator().sayNow(reversed);
        ci.cancel();
    }
}
