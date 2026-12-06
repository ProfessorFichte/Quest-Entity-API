package com.qeapi.client;

import com.qeapi.QuestAPI;
import com.qeapi.item.QuestItems;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// Quest items from every mod share one item, told apart by custom_model_data.
// Each mod ships its models as <namespace>:models/item/quest_item/<custom_model_data>.json,
// they are collected here on every resource reload and picked per stack at render time.
public final class QuestItemModels {

    public static final String MODEL_DIR = "item/quest_item";

    private static volatile Map<Integer, ResourceLocation> modelsByData = Map.of();
    private static Function<ResourceLocation, BakedModel> bakedLookup;

    private QuestItemModels() {}

    // returns the model ids the loader has to load in addition to the normal ones
    public static List<ResourceLocation> discover(ResourceManager resourceManager) {
        String folder = "models/" + MODEL_DIR + "/";
        Map<Integer, ResourceLocation> found = new HashMap<>();
        for (ResourceLocation file : resourceManager.listResources("models/" + MODEL_DIR,
                path -> path.getPath().endsWith(".json")).keySet()) {
            String name = file.getPath().substring(folder.length(), file.getPath().length() - ".json".length());
            int customModelData;
            try {
                customModelData = Integer.parseInt(name);
            } catch (NumberFormatException e) {
                continue;
            }
            ResourceLocation modelId = ResourceLocation.fromNamespaceAndPath(file.getNamespace(), MODEL_DIR + "/" + name);
            ResourceLocation previous = found.putIfAbsent(customModelData, modelId);
            if (previous != null && !previous.equals(modelId)) {
                QuestAPI.LOGGER.warn("Quest item custom_model_data {} is used by {} and {}, keeping {}",
                        customModelData, previous, modelId, previous);
            }
        }
        modelsByData = Map.copyOf(found);
        return List.copyOf(found.values());
    }

    // set by the loader, turns a model id from discover() into the baked model
    public static void setBakedLookup(Function<ResourceLocation, BakedModel> lookup) {
        bakedLookup = lookup;
    }

    public static BakedModel resolve(ItemStack stack, BakedModel fallback) {
        if (bakedLookup == null || stack.getItem() != QuestItems.QUEST_ITEM) return fallback;
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (data == null) return fallback;
        ResourceLocation modelId = modelsByData.get(data.value());
        if (modelId == null) return fallback;
        BakedModel model = bakedLookup.apply(modelId);
        return model != null ? model : fallback;
    }
}
