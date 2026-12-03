package com.qeapi.fabric.client.compat;

import com.qeapi.config.QuestAPIVisualConfig;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.shedaniel.autoconfig.AutoConfig;

// Opens the visual (client rendering) config - the functional (server) half lives in its own file
// under config/quest_api/ and is meant to be edited directly, same as any other server-side config.
public final class ModMenuCompatibility implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> AutoConfig.getConfigScreen(QuestAPIVisualConfig.class, parent).get();
    }
}
