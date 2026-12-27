// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

//? if fabric || neoforge {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?}
import dev.hopline.client.InviteFields;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Style;
//? if >=1.16
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiFunction;

/**
 * Any text box holding a invite code (a secret) shows it masked and can hold it whole. The vanilla
 * server screens get this from {@link ServerListBridge#setupInviteField}; this covers boxes from menu
 * mods that replace those screens (Dreams Menu, etc.).
 */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @Shadow private String value;
    @Shadow private int maxLength;

    //? if >=1.21.9 {
    /*// Formatting goes through applyFormat(String, int) since the formatter list replaced the BiFunction.
    @Inject(method = "applyFormat", at = @At("HEAD"), cancellable = true)
    private void hopline$maskInvite(String text, int firstIndex,
                                     org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<FormattedCharSequence> cir) {
        if (InviteFields.isInvite(value)) {
            String masked = InviteFields.maskedInvite(text, firstIndex, value);
            if (!masked.equals(text)) cir.setReturnValue(FormattedCharSequence.forward(masked, Style.EMPTY));
        }
    }
    *///?} else if fabric || neoforge {
    @WrapOperation(method = /*? if >=1.19.4 {*/"renderWidget"/*?} else {*//*"renderButton"*//*?}*/, at = @At(value = "INVOKE",
        target = "Ljava/util/function/BiFunction;apply(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object hopline$maskInvite(BiFunction<Object, Object, Object> formatter, Object text, Object firstIndex,
                                       Operation<Object> original) {
        if (text instanceof String && firstIndex instanceof Integer && InviteFields.isInvite(value)) {
            String s = (String) text;
            String masked = InviteFields.maskedInvite(s, (Integer) firstIndex, value);
            if (!masked.equals(s)) return /*? if >=1.16 {*/FormattedCharSequence.forward(masked, Style.EMPTY)/*?} else {*//*masked*//*?}*/;
        }
        return original.call(formatter, text, firstIndex);
    }
    //?} else {
    /*@Shadow private int displayPos;

    // Forge up to 1.20.1 does not bundle MixinExtras. A @Redirect of the formatter would stop the game when another
    // mod redirects it too, so the visible text is masked where it is computed (the mask keeps its length).
    @ModifyVariable(method = /^? if >=1.19.4 {^/"renderWidget"/^?} else if >=1.14 {^//^"renderButton"^//^?} else {^//^"render(IIF)V"^//^?}^/, at = @At("STORE"), ordinal = 0)
    private String hopline$maskInvite(String visible) {
        return InviteFields.isInvite(value) ? InviteFields.maskedInvite(visible, displayPos, value) : visible;
    }
    *///?}

    @Inject(method = "insertText", at = @At("HEAD"))
    private void hopline$roomForInvite(String text, CallbackInfo ci) {
        if (maxLength < 4096 && (InviteFields.isInvite(text) || InviteFields.isInvite(value))) maxLength = 4096;
    }

    @Inject(method = "setValue", at = @At("HEAD"))
    private void hopline$roomForInviteValue(String text, CallbackInfo ci) {
        if (maxLength < 4096 && InviteFields.isInvite(text)) maxLength = 4096;
    }
}
