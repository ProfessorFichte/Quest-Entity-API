# Mod Author API

You can hook your own entity into Quest API by implementing `QuestEntity`. You don't need assignments for it.

```java
public class MyQuestNpc extends PathfinderMob implements QuestEntity {
    @Override
    public ResourceLocation getQuestPoolId() {
        return ResourceLocation.fromNamespaceAndPath("mymod", "my_npc_quests");
    }
}
```

`getQuestPoolId()` returns the tag that holds the pool, see [Tags and Pools](Tags-and-Pools).
The entity gets its quest data the first time it's loaded or a player comes close, so markers and the journal work like on a villager.

## Optional overrides

- `canProvideQuests()`: return false and the entity offers nothing right now. Right-click and sneak + right-click both do nothing then. Default: true.
- `getPoolBehavior()`: `PoolBehavior.DEFAULT` by default. It sets tier gating and selection, the same as `tier_gating` and `selection` in an assignment. It is copied when the entity's quest data is first created, so it only affects new entities.
- `onQuestInteraction(player)`: runs on the server when a player right-clicks the entity. The default opens the quest menu, you can open your own screen or dialog instead.
- `shouldShowQuestMarker()`: checked on the client before the marker is drawn. Default: same as `canProvideQuests()`.
- `getQuestInteractionPriority()`: 0 or higher (default 0) means a normal right-click opens the quests and your entity's own interaction is skipped. Below 0 your entity keeps its right-click, and players open the quests with sneak + right-click.

## Lower-level access

`com.qeapi.api.QuestEntityAccess` has static methods for direct control, such as `acceptQuest`, `dismissQuest` and `completeQuest`, plus several state accessors.

- `acceptQuest` returns false if the player already has an active quest with that giver, or if a `deliver_item` target can't be found.
- `completeQuest` consumes `bring_item` items and fires the quest-complete advancement trigger, like a normal claim.

## Quest blocks

Blocks work the same way. Extend `com.qeapi.block.QuestBlock` instead. See [Quest Blocks](Quest-Blocks) for the data side.

Your own tasks, rewards and requirements are covered in [Custom Tasks, Rewards and Requirements](Custom-Types).

Quest content can also be shipped as a datapack and resource pack instead of inside your jar. See [Content Packs](Content-Packs).
