# Datagen

Instead of writing quest JSON by hand, you can generate it in Java. Extend `QuestProvider` and describe quests with the builder API. It writes the quest JSON and the tag file for you.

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

## Registering the provider

- **Fabric**: implement `DataGeneratorEntrypoint`, register it under the `fabric-datagen` entrypoint, and run `runDatagen`.
- **NeoForge**: listen for `GatherDataEvent` and call `event.getGenerator().addProvider(...)`.

## Output folder

Point datagen at its own folder. This project uses `common/src/main/generated`. Don't point it at `src/main/resources`. The generator deletes anything in its output folder that a provider didn't write.

## More

- `ExampleQuestProvider` is a full working example. [Quests](Quests#example-quests) lists what each of its pools shows.
- `QuestProvider` lists every builder method.
- Quest items: `questItem(...)` builds one. See [Task Filters and Quest Items](Task-Filters-and-Quest-Items#quest-items).
- `choiceGroup("id")` on a task type's builder sets its choice group. See [Task Completion Modes](Task-Completion-Modes#datagen).
