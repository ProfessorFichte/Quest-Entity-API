package com.qeapi.fabric;

import com.qeapi.datagen.ExampleQuestProvider;
import com.qeapi.datagen.LangProvider;
import com.qeapi.datagen.QuestItemModelProvider;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class ModDataGenerator implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator fabricDataGenerator) {
        FabricDataGenerator.Pack pack = fabricDataGenerator.createPack();
        pack.addProvider((FabricDataGenerator.Pack.Factory<ExampleQuestProvider>) ExampleQuestProvider::new);
        pack.addProvider((FabricDataGenerator.Pack.Factory<LangProvider>) output ->
                new LangProvider(output, "quest_api", new ExampleQuestProvider(output)));
        pack.addProvider((FabricDataGenerator.Pack.Factory<QuestItemModelProvider>) output ->
                new QuestItemModelProvider(output, "quest_api", new ExampleQuestProvider(output)));
    }
}
