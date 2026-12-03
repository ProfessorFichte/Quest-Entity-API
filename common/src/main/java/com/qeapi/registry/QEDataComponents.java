package com.qeapi.registry;

import com.qeapi.QuestAPI;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;

public final class QEDataComponents {

    private QEDataComponents() {}

    public static final ResourceLocation QUEST_POOL_ID = QuestAPI.id("quest_pool");

    // set on a QuestBlock's BlockItem stack (e.g. via /give's component argument) to assign a
    // specific quest pool tag to that one placed instance, overriding whatever a matching
    // block_quest_assignment would otherwise pick - see QuestBlock.setPlacedBy.
    public static final DataComponentType<ResourceLocation> QUEST_POOL = DataComponentType.<ResourceLocation>builder()
            .persistent(ResourceLocation.CODEC)
            .networkSynchronized(ResourceLocation.STREAM_CODEC)
            .build();

    public static void init() {
        QuestAPI.LOGGER.debug("Initializing Quest API data components");
    }
}
