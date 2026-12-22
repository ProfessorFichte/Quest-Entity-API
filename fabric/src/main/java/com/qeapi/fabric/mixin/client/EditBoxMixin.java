package com.qeapi.fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.qeapi.client.gui.widget.ShadowlessEditBox;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EditBox.class)
public abstract class EditBoxMixin {

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)I"))
    private int quest_api$drawText(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color,
                                   Operation<Integer> original) {
        return quest_api$isShadowless() ? graphics.drawString(font, text, x, y, color, false)
                : original.call(graphics, font, text, x, y, color);
    }

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"))
    private int quest_api$drawHint(GuiGraphics graphics, Font font, Component text, int x, int y, int color,
                                   Operation<Integer> original) {
        return quest_api$isShadowless() ? graphics.drawString(font, text, x, y, color, false)
                : original.call(graphics, font, text, x, y, color);
    }

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)I"))
    private int quest_api$drawCursor(GuiGraphics graphics, Font font, String text, int x, int y, int color,
                                     Operation<Integer> original) {
        return quest_api$isShadowless() ? graphics.drawString(font, text, x, y, color, false)
                : original.call(graphics, font, text, x, y, color);
    }

    @Unique
    private boolean quest_api$isShadowless() {
        return (Object) this instanceof ShadowlessEditBox;
    }
}
