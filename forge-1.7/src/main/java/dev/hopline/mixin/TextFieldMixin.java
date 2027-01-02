// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.mixin;

import dev.hopline.client.InviteFields;
import dev.hopline.mc.FormattedCharSequence;
import dev.hopline.mc.FormattedTextField;
import kotlin.jvm.functions.Function2;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A text box with an invite (a secret) shows it masked and has room for it, in any screen. */
@Mixin(GuiTextField.class)
public abstract class TextFieldMixin implements FormattedTextField {
    @Shadow private String text;
    @Shadow private int maxStringLength;
    @Shadow private int lineScrollOffset;
    @Shadow private int selectionEnd;
    @Shadow @Final private FontRenderer field_146211_a;

    @Shadow public abstract int getWidth();

    @Unique
    private Function2<? super String, ? super Integer, FormattedCharSequence> hopline$formatter;

    @Override
    public void hopline$setFormatter(Function2<? super String, ? super Integer, FormattedCharSequence> formatter) {
        hopline$formatter = formatter;
    }

    /** The visible text, as it is about to be drawn. A mask keeps the length: the cursor is placed with it. */
    @ModifyVariable(method = "drawTextBox", at = @At("STORE"), ordinal = 0)
    private String hopline$maskInvite(String visible) {
        if (hopline$formatter != null) return hopline$formatter.invoke(visible, lineScrollOffset).getText();
        return InviteFields.isInvite(text) ? InviteFields.maskedInvite(visible, lineScrollOffset, text) : visible;
    }

    @Inject(method = "writeText", at = @At("HEAD"))
    private void hopline$roomForInvite(String added, CallbackInfo ci) {
        if (maxStringLength < 4096 && (InviteFields.isInvite(added) || InviteFields.isInvite(text))) maxStringLength = 4096;
    }

    @Inject(method = "setText", at = @At("HEAD"))
    private void hopline$roomForInviteValue(String value, CallbackInfo ci) {
        if (maxStringLength < 4096 && InviteFields.isInvite(value)) maxStringLength = 4096;
    }

    /** The game counts letters, not their width: the end of a long invite stayed out and a white block was drawn. */
    @Inject(method = "setSelectionPos", at = @At("TAIL"))
    private void hopline$keepCursorInside(int position, CallbackInfo ci) {
        if (field_146211_a == null || !InviteFields.isInvite(text)) return;
        while (selectionEnd > lineScrollOffset + field_146211_a.trimStringToWidth(text.substring(lineScrollOffset), getWidth()).length()) {
            lineScrollOffset++;
        }
    }
}
