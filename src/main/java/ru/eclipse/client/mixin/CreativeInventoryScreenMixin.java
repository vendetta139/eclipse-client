package ru.eclipse.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemGroup;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin extends HandledScreen<CreativeInventoryScreen.CreativeScreenHandler> {

    @Shadow private static ItemGroup selectedTab;
    @Shadow private TextFieldWidget searchBox;
    @Shadow private Slot deleteItemSlot;
    @Shadow public abstract boolean isInventoryTabSelected();
    @Shadow protected abstract int getTabX(ItemGroup group);
    @Shadow protected abstract boolean hasScrollbar();

    protected CreativeInventoryScreenMixin(CreativeInventoryScreen.CreativeScreenHandler handler, net.minecraft.entity.player.PlayerInventory inv, Text title) {
        super(handler, inv, title);
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"
            )
    )
    private void onEclipseCreativeTexture(
            DrawContext context, RenderPipeline pipeline, Identifier sprite,
            int dx, int dy, float u, float v, int w, int h, int texW, int texH
    ) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) {
            if (this.searchBox != null) {
                this.searchBox.setEditableColor(-1);
            }
            context.drawTexture(pipeline, sprite, dx, dy, u, v, w, h, texW, texH);
            return;
        }
        if (this.searchBox != null) {
            this.searchBox.setEditableColor(CustomInventoryRenderer.isInvertedTheme() ? 0xFF09090B : -1);
        }
        float alpha = CustomInventoryRenderer.getAlpha(this);
        boolean invTab = this.isInventoryTabSelected();
        boolean searchVisible = this.searchBox != null && this.searchBox.isVisible();
        boolean searchFocused = searchVisible && this.searchBox.isFocused();
        int selRelX = selectedTab != null ? this.getTabX(selectedTab) : -1;
        boolean selTop = selectedTab != null && selectedTab.getRow() == ItemGroup.Row.TOP;
        int delX = (invTab && this.deleteItemSlot != null) ? this.deleteItemSlot.x : -1;
        int delY = (invTab && this.deleteItemSlot != null) ? this.deleteItemSlot.y : -1;
        boolean delEmpty = this.deleteItemSlot == null || !this.deleteItemSlot.hasStack();

        CustomInventoryRenderer.drawCreativeBackground(
                context, this, this.x, this.y, this.backgroundWidth, this.backgroundHeight,
                invTab, searchVisible, searchFocused, selRelX, selTop,
                delX, delY, delEmpty, alpha
        );
        if (selectedTab != null && selectedTab.hasScrollbar()) {
            CustomInventoryRenderer.drawCreativeScrollbar(context, this.x + 175, this.y + 18, alpha);
        }
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
            )
    )
    private void onEclipseCreativeScroller(
            DrawContext context, RenderPipeline pipeline, Identifier sprite, int dx, int dy, int w, int h
    ) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) {
            context.drawGuiTexture(pipeline, sprite, dx, dy, w, h);
            return;
        }
        CustomInventoryRenderer.drawCreativeScrollThumb(
                context, dx, dy, this.hasScrollbar(), CustomInventoryRenderer.getAlpha(this)
        );
    }

    @Inject(method = "renderTabIcon", at = @At("HEAD"), cancellable = true)
    private void onEclipseRenderTabIcon(DrawContext context, int mouseX, int mouseY, ItemGroup group, CallbackInfo ci) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) return;
        boolean selected = (group == selectedTab);
        boolean isTopRow = (group.getRow() == ItemGroup.Row.TOP);
        int tabX = this.x + this.getTabX(group);
        int tabY = this.y - (isTopRow ? 28 : -(this.backgroundHeight - 4));
        boolean hovered = !selected && mouseX > tabX && mouseY > tabY && mouseX < tabX + 26 && mouseY < tabY + 32;
        if (hovered) {
            context.setCursor(StandardCursors.POINTING_HAND);
        }
        CustomInventoryRenderer.drawCreativeTab(
                context, tabX, tabY, this.y, this.backgroundHeight,
                selected, isTopRow, hovered, group, CustomInventoryRenderer.getAlpha(this)
        );
        ci.cancel();
    }

    @Redirect(
            method = "drawForeground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"
            )
    )
    private void onEclipseCreativeTitle(DrawContext context, TextRenderer tr, Text text, int tx, int ty, int color, boolean shadow) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) {
            context.drawText(tr, text, tx, ty, color, shadow);
            return;
        }
        CustomInventoryRenderer.drawForegroundText(context, tr, text, tx, ty, color, CustomInventoryRenderer.getAlpha(this));
    }
}
