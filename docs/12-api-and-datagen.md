# Mod-Author API & Datagen

## Mod-author API

Implement `QuestEntity` on your own entity class to hook it in directly instead of using assignments:

```java
public class MyQuestNpc extends PathfinderMob implements QuestEntity {
    @Override
    public ResourceLocation getQuestPoolId() {
        return ResourceLocation.fromNamespaceAndPath("mymod", "my_npc_quests");
    }
}
```

Optional overrides: `canProvideQuests()`, `onQuestInteraction(player)`, `shouldShowQuestMarker()`,
`getQuestInteractionPriority()`. For lower-level control, `com.qeapi.api.QuestEntityAccess` has
static methods like `acceptQuest`, `dismissQuest`, `completeQuest`, and various state accessors.
`acceptQuest` returns false if the player already has an active quest with that giver or if a
`deliver_item` target can't be found. `completeQuest` consumes `bring_item` items and fires the
quest-complete advancement trigger, like a normal claim.

Blocks work the same way, just with `com.qeapi.block.QuestBlock` instead - see [Quest blocks](02-quest-blocks.md).

## Datagen

Extend `QuestProvider` and describe quests with the builder API - it generates the quest JSON and
tag file for you:

```java
public class MyQuestProvider extends QuestProvider {
    public MyQuestProvider(PackOutput output) { super(output, "mymod"); }

    @Override
    protected void addQuests() {
        createPool("villager")
            .tier(1)
                .quest("gather_wheat")
                    .name(Component.translatable("quest.mymod.gather_wheat.name"))
                    .task(bringItem(Items.WHEAT, 16))
                    .reward(experience(50))
                    .rewardChoicePool(1, item(Items.DIAMOND, 2), item(Items.EMERALD, 6))
                    .add()
            .build();
    }
}
```

- **Fabric**: implement `DataGeneratorEntrypoint`, register it under `"fabric-datagen"`, run
  `runDatagen`.
- **NeoForge**: listen for `GatherDataEvent` and `event.getGenerator().addProvider(...)`.

Point datagen at its own directory (this project uses `common/src/main/generated`), never at
`src/main/resources` - the generator deletes anything under its output that a provider didn't write.
See `ExampleQuestProvider` for a full worked example and `QuestProvider` for every builder method.
Quest content can also ship as a standalone datapack+resourcepack instead of inside a mod jar - see
the `packs/` folder for two working examples.
