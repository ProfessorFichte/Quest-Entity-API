package com.qeapi.mixin.client;

import com.qeapi.QuestAPI;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.client.gui.widget.CommonGuiTextures;
import com.qeapi.client.gui.widget.ScreenTab;
import com.qeapi.network.ClientPacketSender;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<MerchantMenu> {

    @Unique
    private boolean quest_api$hasQuests = false;

    @Unique
    private int quest_api$merchantEntityId = -1;

    public MerchantScreenMixin() {
        super(null, null, null);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void quest_api$addQuestButton(CallbackInfo ci) {
        ClientQuestCache.setOpenedFromMerchant(false);
        quest_api$merchantEntityId = ClientQuestCache.getLastMerchantEntityId();
        UUID merchantUuid = ClientQuestCache.getLastMerchantEntityUuid();

        quest_api$hasQuests = merchantUuid != null && ClientQuestCache.hasQuests(merchantUuid);

        QuestAPI.LOGGER.debug("MerchantScreen init: entityId={}, uuid={}, hasQuests={}",
                quest_api$merchantEntityId, merchantUuid, quest_api$hasQuests);

        if (quest_api$hasQuests && quest_api$merchantEntityId != -1) {
            int tabX = this.leftPos + 124;
            int tabY = this.topPos - ScreenTab.HEIGHT + ScreenTab.WINDOW_OVERLAP;
            this.addRenderableWidget(ScreenTab.selected(tabX, tabY, CommonGuiTextures.TRADE_SCREEN_TABS,
                    ScreenTab.TRADE_ICON, Component.translatable("gui.quest_api.trade")));
            this.addRenderableWidget(ScreenTab.unselected(tabX + ScreenTab.STEP, tabY, CommonGuiTextures.TRADE_SCREEN_TABS,
                    ScreenTab.QUESTS_ICON, Component.translatable("gui.quest_api.quests"),
                    this::quest_api$openQuestScreen));
        }
    }

    @Unique
    private void quest_api$openQuestScreen() {
        if (quest_api$merchantEntityId == -1) {
            QuestAPI.LOGGER.warn("Cannot open quest screen: merchant entity ID not tracked");
            return;
        }

        QuestAPI.LOGGER.debug("Opening quest screen for merchant entity {}", quest_api$merchantEntityId);

        ClientQuestCache.setOpenedFromMerchant(true);

        ClientPacketSender.sendRequestQuestMenu(quest_api$merchantEntityId);
    }
}
