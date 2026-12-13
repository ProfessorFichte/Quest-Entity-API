package com.qeapi.registry;

import com.qeapi.QuestAPI;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;

public final class QEDataComponents {

    private QEDataComponents() {}

    public static final ResourceLocation QUEST_POOL_ID = QuestAPI.id("quest_pool");

    // Set on a QuestBlock's BlockItem stack to assign a quest pool tag to that one placed instance (see QuestBlock.setPlacedBy).
    public static final DataComponentType<ResourceLocation> QUEST_POOL = DataComponentType.<ResourceLocation>builder()
            .persistent(ResourceLocation.CODEC)
            .networkSynchronized(ResourceLocation.STREAM_CODEC)
            .build();

    public static void init() {
        QuestAPI.LOGGER.debug("Initializing Quest API data components");
    }
}
