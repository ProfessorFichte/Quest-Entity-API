package com.qeapi.datagen;

import com.qeapi.QuestAPI;
import com.qeapi.data.EntityMatchPredicate;
import com.qeapi.data.EntitySpawnTemplate;
import com.qeapi.data.ItemMatchPredicate;
import com.qeapi.data.MarkerTextureOverrides;
import com.qeapi.data.VillagerFilterData;
import com.qeapi.item.QuestItemDefinition;
import com.qeapi.quest.condition.NoMovementCondition;
import com.qeapi.quest.condition.ProtectEntityCondition;
import com.qeapi.quest.condition.TimeOfDayCondition;
import com.qeapi.quest.reward.ItemReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.function.RandomEnchantmentFunction;
import com.qeapi.quest.reward.function.SetComponentsFunction;
import com.qeapi.quest.reward.function.SetCountFunction;
import com.qeapi.quest.reward.function.SetEnchantmentsFunction;
import com.qeapi.quest.reward.function.SetLoreFunction;
import com.qeapi.quest.reward.function.SetNameFunction;
import com.qeapi.quest.reward.function.SetPowerLevelFunction;
import com.qeapi.quest.task.ApplyStatusEffectTask;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.DealDamageAmountTask;
import com.qeapi.quest.task.DeliverItemTask;
import com.qeapi.quest.task.DoHealingAmountTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.FindStructureTask;
import com.qeapi.quest.task.QuestLineChoiceTask;
import com.qeapi.quest.task.SpellBindTask;
import com.qeapi.quest.task.VisitBiomeTask;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;
import java.util.Optional;

public class ExampleQuestProvider extends QuestProvider {

    public ExampleQuestProvider(PackOutput output) {
        super(output, "quest_api");
    }

    @Override
    protected void addQuests() {
        addTaskExamples();
        addCombatExamples();
        addDeliveryExamples();
        addQuestItemExamples();
        addRewardExamples();
        addQuestFlowExamples();
        addQuestPathExample();
        addQuestLineExample();
        addModCompatExamples();
        addPresentationExample();
    }

    private void addTaskExamples() {
        createPool("example_tasks")
                .followOrder(false)
                .tier(1)
                    .quest("gathering")
                        .name("A Day's Work")
                        .description("There is always something to do around here. Work the land, eat well and see a bit of the world.")
                        .task(mineBlock(Blocks.OAK_LOG, 16))
                        .task(bringItemTag(ItemTags.WOOL, 8))
                        .task(fishing(5))
                        .task(plantCrops(Blocks.WHEAT, 10))
                        .task(harvestCrops(10))
                        .task(tradeWithVillager(5, "farmer", "shepherd", "fisherman"))
                        .task(brewPotion(Potions.SWIFTNESS.value(), 3))
                        .task(itemUsed(Items.GOLDEN_APPLE, 1))
                        .task(blocksTraveled(500))
                        .reward(item(Items.EMERALD, 6))
                        .reward(statusEffect(MobEffects.REGENERATION, 60 * 20, 1))
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("crafting")
                        .name("The Smith's Apprentice")
                        .description("Show me that you can handle every station of a workshop, then bring me two swords to inspect. The diamond one has to be enchanted.")
                        .task(crafting(Items.CRAFTING_TABLE, 1))
                        .task(smithing(1))
                        .task(anvilRepair(1))
                        .task(enchanting(1))
                        .task(BringItemTask.builder().item(Items.DIAMOND_SWORD).amount(1)
                                .itemPredicate(ItemMatchPredicate.hasComponents("minecraft:enchantments")).build())
                        .task(BringItemTask.builder().item(Items.IRON_SWORD).amount(1)
                                .itemPredicate(new ItemMatchPredicate(List.of(), List.of(ItemTags.SWORDS))).build())
                        .reward(enchantRandomly(2))
                        .reward(enchantSpecific("minecraft:sharpness", 3))
                        .reward(experience(100))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("exploration")
                        .name("Uncharted Lands")
                        .description("Visit the desert and the jungle. I marked a mineshaft on your map, and there should be an old igloo not far from here.")
                        .task(VisitBiomeTask.builder()
                                .biomeIds("minecraft:desert", "minecraft:jungle")
                                .amount(2)
                                .build())
                        .task(findStructureWithMap("minecraft:mineshaft", 10000))
                        .task(FindStructureTask.ofWithMap("minecraft:igloo/top").withPlacement(120))
                        .reward(item(Items.SPYGLASS, 1))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .tier(4)
                    .quest("world_events")
                        .name("Hero of the Realm")
                        .description("Win a raid of level 2 or higher, or clear an ominous trial spawner. Either one will do.")
                        .decision(1)
                        .task(raidComplete(1, 2))
                        .task(trialSpawnerComplete(1, true))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .build();
    }

    private void addCombatExamples() {
        createPool("example_combat")
                .followOrder(false)
                .tier(1)
                    .quest("kill_filters")
                        .name("Monster Hunter")
                        .description("Every monster has its own way to be hunted. Mind where you fight, what you fight with and what your target looks like.")
                        .task(EntityKillTask.builder()
                                .entityTag(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace("undead")))
                                .amount(2)
                                .inBiomeTag(BiomeTags.IS_FOREST)
                                .build())
                        .task(entityKillInDimension(EntityType.PIGLIN, 5, "minecraft:the_nether"))
                        .task(EntityKillTask.builder().entityId("minecraft:skeleton").amount(1)
                                .minRange(40)
                                .build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(3)
                                .damageTypes(ResourceLocation.withDefaultNamespace("explosion"),
                                        ResourceLocation.withDefaultNamespace("player_explosion"))
                                .build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(1)
                                .requiredItemId(Items.DIAMOND_SWORD)
                                .minAttributeValue(15.0)
                                .build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(1)
                                .entityPredicate(EntityMatchPredicate.equipment("minecraft:diamond_helmet")).build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(1)
                                .entityPredicate(new EntityMatchPredicate(List.of(), List.of(),
                                        List.of(ResourceLocation.withDefaultNamespace("weakness")),
                                        Optional.of("Cursed"), Optional.empty())).build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .entityPredicate(EntityMatchPredicate.nbt("{IsBaby:1b}")).build())
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("combat_skills")
                        .name("Combat Training")
                        .description("Hit hard, fight dirty and keep yourself and your friends alive.")
                        .task(DealDamageAmountTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(100)
                                .build())
                        .task(ApplyStatusEffectTask.builder()
                                .effectId(ResourceLocation.withDefaultNamespace("poison"))
                                .amount(3)
                                .target(ApplyStatusEffectTask.Target.OTHERS)
                                .build())
                        .task(DoHealingAmountTask.builder()
                                .amount(50)
                                .healTarget(DoHealingAmountTask.HealTarget.EITHER)
                                .build())
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("tomb_guardians")
                        .name("Tomb Guardians")
                        .description("Something has woken up inside the desert pyramid. Follow the map and put the guardians to rest.")
                        .task(EntityKillTask.builder().entityId("minecraft:husk").amount(5)
                                .inStructure("minecraft:desert_pyramid").providesMap(true)
                                .spawnWhileActive(80, 4, 24, EntitySpawnTemplate.builder()
                                        .equipment(EquipmentSlot.HEAD, Items.GOLDEN_HELMET)
                                        .equipment(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD)
                                        .customName("Tomb Guardian")
                                        .attribute("minecraft:generic.max_health", 40)
                                        .build())
                                .build())
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .build();
    }

    private void addDeliveryExamples() {
        createPool("example_delivery")
                .followOrder(false)
                .tier(1)
                    .quest("hungry_herd")
                        .name("The Hungry Herd")
                        .description("Three cows are waiting for their hay. Bring one bale to each of them.")
                        .task(DeliverItemTask.builder().item(Items.HAY_BLOCK).amount(1).targetCount(3)
                                .targetEntityId("minecraft:cow").spawnEntity(40, null).build())
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("bread_for_the_librarian")
                        .name("Bread for the Librarian")
                        .description("An experienced librarian from the plains forgot to eat again. Bring over some bread.")
                        .task(DeliverItemTask.builder().item(Items.BREAD).amount(1)
                                .targetEntityId("minecraft:villager")
                                .villagerFilter(VillagerFilterData.professions("minecraft:librarian")
                                        .withBiomes("minecraft:plains").withTradingLevel(2))
                                .spawnEntity(60, null).build())
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("a_treat_for_berta")
                        .name("A Treat for Berta")
                        .description("Berta is my favorite cow. Bring her some wheat, and make sure nothing happens to her.")
                        .task(DeliverItemTask.builder().item(Items.WHEAT).amount(1)
                                .targetEntityId("minecraft:cow")
                                .entityPredicate(new EntityMatchPredicate(List.of(), List.of(), List.of(),
                                        Optional.of("Berta"), Optional.empty()))
                                .spawnEntity(40, 64, EntitySpawnTemplate.builder()
                                        .customName("Berta")
                                        .attribute("minecraft:generic.max_health", 30)
                                        .build())
                                .onTargetLost(DeliverItemTask.OnTargetLost.FAIL)
                                .build())
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();
    }

    private void addQuestItemExamples() {
        QuestItemDefinition stolenHammer = questItem(
                ResourceLocation.fromNamespaceAndPath("quest_api", "item/test_hammer"),
                1001, "Stolen Smith's Hammer");
        QuestItemDefinition piglinTrophy = questItem(
                ResourceLocation.withDefaultNamespace("item/gold_ingot"),
                1002, "Piglin Bastion Trophy");
        QuestItemDefinition fortressRelic = questItem(
                ResourceLocation.withDefaultNamespace("item/blaze_rod"),
                1003, "Fortress Relic");
        QuestItemDefinition minersLocket = questItem(
                ResourceLocation.withDefaultNamespace("item/amethyst_shard"),
                1004, "Miner's Locket");
        QuestItemDefinition guardHelm = questItem(
                ResourceLocation.withDefaultNamespace("item/iron_helmet"),
                1005, "Tomb Guard's Helm");

        createPool("example_quest_items")
                .tier(1)
                    .quest("relic_hunt")
                        .name("Relic Hunt")
                        .description("Pillagers at an outpost stole a hammer, a husk with a diamond helmet carries a guard's helm, and the bastions and fortresses of the Nether hide relics of their own. The locket was lost somewhere in diamond ore.")
                        .task(ConditionalDropTask.builder()
                                .questItem(stolenHammer)
                                .amount(1)
                                .entityId(ResourceLocation.withDefaultNamespace("pillager"))
                                .inStructure("minecraft:pillager_outpost")
                                .mobDropChance(0.5)
                                .build())
                        .task(bringItemQuestItem(stolenHammer, 1))
                        .task(ConditionalDropTask.builder()
                                .questItem(guardHelm)
                                .amount(1)
                                .entityId("minecraft:husk")
                                .mobEntityPredicate(EntityMatchPredicate.equipment("minecraft:diamond_helmet"))
                                .build())
                        .task(bringItemQuestItem(guardHelm, 1))
                        .task(ConditionalDropTask.builder()
                                .questItem(piglinTrophy)
                                .amount(1)
                                .lootTableIds(
                                        "minecraft:chests/bastion_treasure",
                                        "minecraft:chests/bastion_other",
                                        "minecraft:chests/bastion_bridge",
                                        "minecraft:chests/bastion_hoglin_stable")
                                .chestDropChance(0.2)
                                .build())
                        .task(bringItemQuestItem(piglinTrophy, 1))
                        .task(ConditionalDropTask.builder()
                                .questItem(fortressRelic)
                                .amount(1)
                                .chestInStructures("minecraft:fortress")
                                .chestDropChance(0.2)
                                .build())
                        .task(bringItemQuestItem(fortressRelic, 1))
                        .task(ConditionalDropTask.builder()
                                .questItem(minersLocket)
                                .amount(1)
                                .lootTableIds("minecraft:blocks/diamond_ore")
                                .chestDropChance(0.2)
                                .build())
                        .task(bringItemQuestItem(minersLocket, 1))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .build();
    }

    private void addRewardExamples() {
        createPool("example_rewards")
                .followOrder(false)
                .tier(1)
                    .quest("legendary_blade")
                        .name("The Legendary Blade")
                        .description("Bring me the iron and I will forge you a blade that people will sing about.")
                        .task(bringItem(Items.IRON_INGOT, 8))
                        .reward(ItemReward.builder().item(Items.DIAMOND_SWORD)
                                .addFunction(new SetEnchantmentsFunction(List.of(
                                        new SetEnchantmentsFunction.EnchantmentEntry(Enchantments.SHARPNESS.location(), 5),
                                        new SetEnchantmentsFunction.EnchantmentEntry(Enchantments.UNBREAKING.location(), 3)
                                ), true))
                                .addFunction(new SetNameFunction(Component.literal("Legendary Blade")
                                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)))
                                .addFunction(new SetLoreFunction(List.of(
                                        Component.literal("Forged in dragon fire").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                                )))
                                .addFunction(new SetComponentsFunction(DataComponentPatch.builder()
                                        .set(DataComponents.RARITY, Rarity.EPIC)
                                        .build()))
                                .build())
                        .reward(ItemReward.builder().item(Items.BOOK).amount(1)
                                .addFunction(new RandomEnchantmentFunction(2, false)).build())
                        .reward(ItemReward.builder().item(Items.EMERALD).amount(1)
                                .addFunction(new SetCountFunction(12)).build())
                        .reward(lootTable("minecraft:chests/simple_dungeon"))
                        .reward(advancement("minecraft:adventure/kill_a_mob"))
                        .reward(command(
                                "title {player} title {\"text\":\"Legendary!\",\"color\":\"gold\"}",
                                "Title: Legendary"))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("choose_your_gear")
                        .name("Choose Your Gear")
                        .description("I will mend everything you wear. After that, pick what helps you most.")
                        .task(bringItem(Items.GOLD_INGOT, 3))
                        .reward(experience(100))
                        .reward(enhanceEquipment(repairItem()))
                        .rewardChoicePoolOptions(1,
                                RewardChoicePool.Option.of(item(Items.DIAMOND, 2)),
                                RewardChoicePool.Option.of(enhanceEquipment(
                                        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET),
                                        enchantRandomly(2))),
                                new RewardChoicePool.Option(spellScrollFromEquippedBook(1, 3), Optional.of("spell_engine")))
                        .rewardChoicePool(2,
                                enhanceItemRestricted(ItemTags.ARMOR_ENCHANTABLE, enchantSpecific("minecraft:protection", 3)),
                                enhanceItem(repairItem(), enchantSpecific("minecraft:unbreaking", 3)),
                                upgradeEnchantment("minecraft:protection", 1, 5),
                                statusEffect(MobEffects.DAMAGE_BOOST, 60 * 20, 1),
                                item(Items.TOTEM_OF_UNDYING, 1))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("maps_and_journeys")
                        .name("Maps and Journeys")
                        .description("Paper for a mapmaker, maps for an adventurer. If you are in a hurry, I can also send you somewhere.")
                        .task(bringItem(Items.PAPER, 8))
                        .reward(mapToStructure("minecraft:mineshaft", 10000))
                        .reward(mapToRandomStructure(6000, "minecraft:trail_ruins", "minecraft:shipwreck",
                                "minecraft:ruined_portal", "minecraft:igloo"))
                        .reward(mapToStructureTag(StructureTags.ON_TRIAL_CHAMBERS_MAPS, 6000))
                        .rewardChoicePool(1,
                                teleportToStructure("minecraft:mineshaft", 10000),
                                teleportToBiome("minecraft:desert"),
                                teleportToCoordinates(0, 100, 0))
                        .weight(100)
                        .add()
                .build();
    }

    private void addQuestFlowExamples() {
        createPool("example_task_order")
                .tier(1)
                    .quest("nether_expedition")
                        .name("Nether Expedition")
                        .description("Enter the Nether first. Then explore it and kill a ghast. After that, find a fortress and kill a blaze or a wither skeleton. Finally, bring me a blaze rod.")
                        .ordered()
                        .task(VisitBiomeTask.builder().biomeTag(BiomeTags.IS_NETHER).amount(1).taskOrder(0).build())
                        .task(VisitBiomeTask.builder().biomeTag(BiomeTags.IS_NETHER).amount(2).taskOrder(1).build())
                        .task(EntityKillTask.builder().entityId("minecraft:ghast").amount(1).taskOrder(1).build())
                        .task(findStructure("minecraft:fortress").withTaskOrder(2))
                        .task(EntityKillTask.builder().entityId("minecraft:blaze").amount(1).taskOrder(2).choiceGroup("fortress_mob").build())
                        .task(EntityKillTask.builder().entityId("minecraft:wither_skeleton").amount(1).taskOrder(2).choiceGroup("fortress_mob").build())
                        .task(BringItemTask.builder().item(Items.BLAZE_ROD).amount(1).taskOrder(3).build())
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();

        createPool("example_conditions")
                .tier(1)
                    .quest("zombie_rush")
                        .name("Zombie Rush")
                        .description("Twenty zombies in ten minutes, and you have to come back alive. Think you can do that?")
                        .condition(timeLimit(600))
                        .condition(noDeath())
                        .task(entityKill("minecraft:zombie", 20))
                        .reward(experience(200))
                        .weight(100)
                        .repeatable()
                        .add()
                .tier(2)
                    .quest("last_chance")
                        .name("Last Chance")
                        .description("Three skeletons, and I want to see you back here within five minutes. I will only ask you once.")
                        .condition(timeLimit(300).untilClaimed())
                        .noRetryAfterFail()
                        .task(entityKill("minecraft:skeleton", 3))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("spider_nest")
                        .name("Spider Nest")
                        .description("Take your time to get ready. But once the first spider is dead, the rest will come for you. Ten of them in three minutes, and stay alive.")
                        .condition(timeLimit(180).startWithFirstProgress())
                        .condition(noDeath().startWithFirstProgress())
                        .task(entityKill("minecraft:spider", 10))
                        .reward(experience(250))
                        .weight(100)
                        .repeatable()
                        .add()
                .tier(4)
                    .quest("peaceful_harvest")
                        .name("Peaceful Harvest")
                        .description("The fields need planting, and I will have no blood on them. Not even monster blood.")
                        .condition(noDamageDealt())
                        .task(plantCrops(20))
                        .reward(experience(150))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("honest_raid")
                        .name("Honest Raid")
                        .description("Clear out an outpost the honest way. No towers, no tunnels through the walls.")
                        .condition(noBlockPlaceIn(List.of("minecraft:pillager_outpost")))
                        .condition(noBlockBreakIn(List.of("minecraft:pillager_outpost")))
                        .task(entityKill("minecraft:pillager", 8))
                        .reward(experience(300))
                        .weight(100)
                        .repeatable()
                        .add()
                .tier(5)
                    .quest("iron_will")
                        .name("Iron Will")
                        .description("Ten skeletons. Take a few arrows if you must, but no healing and none of your fancy apples.")
                        .condition(maxDamage(40))
                        .condition(minHealth(10))
                        .condition(noHealing())
                        .condition(noItemUse("minecraft:enchanted_golden_apple", "minecraft:golden_apple", "minecraft:potion"))
                        .task(entityKill("minecraft:skeleton", 10))
                        .reward(experience(400))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("clean_blood")
                        .name("Clean Blood")
                        .description("Bring down the spiders, but stay clear of their poison. And leave the zombies alone, some of them used to be my neighbours.")
                        .condition(noHarmfulEffects(true))
                        .condition(noEntityKill("minecraft:zombie", "minecraft:zombie_villager"))
                        .task(entityKill("minecraft:spider", 8))
                        .reward(experience(300))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("no_prayers")
                        .name("No Prayers")
                        .description("Let us see how you fight without a healing word.")
                        .condition(noSpellImpact("HEAL"), "spell_engine")
                        .condition(noItemUse("minecraft:potion"))
                        .task(entityKill("minecraft:zombie", 10))
                        .reward(experience(300))
                        .weight(100)
                        .repeatable()
                        .add()
                .tier(6)
                    .quest("night_hunter")
                        .name("Night Hunter")
                        .description("They only crawl out at night, so that is when you hunt. Blade only, no rest, and never let them catch their breath.")
                        .condition(onlyAt(TimeOfDayCondition.Time.NIGHT))
                        .condition(killOnlyWith("#minecraft:swords"))
                        .condition(killStreak(60))
                        .condition(noSleep())
                        .task(entityKill("minecraft:zombie", 15))
                        .reward(experience(400))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("duel_of_honor")
                        .name("Duel of Honor")
                        .description("No armor, no friends, no empty stomach. Just you and five skeletons.")
                        .condition(maxArmor(0))
                        .condition(solo())
                        .condition(minFood(6))
                        .task(entityKill("minecraft:skeleton", 5))
                        .reward(experience(300))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("silent_miner")
                        .name("Silent Miner")
                        .description("The old shafts are not empty. Take the redstone, but walk softly and let nothing notice you.")
                        .condition(stayUndetected(3))
                        .condition(noMovement(NoMovementCondition.Movement.SPRINT, NoMovementCondition.Movement.JUMP))
                        .task(mineBlock(Blocks.REDSTONE_ORE, 10))
                        .reward(experience(300))
                        .weight(100)
                        .repeatable()
                        .add()
                .tier(7)
                    .quest("night_watch")
                        .name("Night Watch")
                        .description("Stay close tonight. If one of us dies, or you run off to haggle, the deal is off.")
                        .condition(stayNearGiver(10, 48))
                        .condition(protect(ProtectEntityCondition.Target.NEARBY, "minecraft:villager"))
                        .condition(noTrading())
                        .task(entityKill("minecraft:zombie", 10))
                        .reward(experience(350))
                        .weight(100)
                        .repeatable()
                        .add()
                    .quest("tomb_oath")
                        .name("Tomb Oath")
                        .description("Free the tomb of its husks, but leave the treasure where it is. Once you are inside, there is no way out until it is done. And keep your torch.")
                        .condition(noContainerOpen(List.of("minecraft:desert_pyramid")))
                        .condition(stayInStructure(5, "minecraft:desert_pyramid"))
                        .condition(keepItem(1, "minecraft:torch"))
                        .task(entityKill("minecraft:husk", 5))
                        .reward(experience(350))
                        .weight(100)
                        .repeatable()
                        .add()
                .build();

        createPool("example_requirements")
                .tier(1)
                    .quest("village_elder")
                        .name("The Village Elder")
                        .description("The elder only speaks to those who returned from the Nether Expedition.")
                        .requirement(completedPools("quest_api:example_task_order"))
                        .requirement(hasLevel(20))
                        .requirement(hasItem(Items.DIAMOND_SWORD, 1))
                        .requirement(hasAdvancement("minecraft:adventure/kill_a_mob"))
                        .requirement(hasLevelZSkill("mining", 1), "levelz")
                        .task(bringItem(Items.EMERALD, 1))
                        .task(bringItem(Items.LAPIS_LAZULI, 8), "spell_engine")
                        .reward(experience(200))
                        .reward(increaseEnchantSlots(1, 6), "enchant_limiter")
                        .weight(100)
                        .add()
                .build();

        createPool("example_daily")
                .tier(1)
                    .quest("gather_wood")
                        .name("Daily: Gather Wood")
                        .description("The stove never stays warm for long. Chop some oak for today.")
                        .task(mineBlock(Blocks.OAK_LOG, 8))
                        .reward(experience(50))
                        .weight(100)
                        .repeatable()
                        .shuffleRefreshingQuests()
                        .add()
                    .quest("gather_stone")
                        .name("Daily: Gather Stone")
                        .description("The wall needs mending again. Break some stone for today.")
                        .task(mineBlock(Blocks.STONE, 8))
                        .reward(experience(50))
                        .weight(100)
                        .repeatable()
                        .shuffleRefreshingQuests()
                        .add()
                .build();
    }

    private void addQuestPathExample() {
        createPool("example_quest_path")
                .tier(1)
                    .quest("choose_a_discipline")
                        .name("Choose a Discipline")
                        .description("Every apprentice must choose a discipline. Bring three books to begin your training, then pick your path.")
                        .task(bringItem(Items.BOOK, 3))
                        .reward(experience(100))
                        .rewardChoicePool(1,
                                setQuestGroup("fire", ResourceLocation.withDefaultNamespace("textures/item/blaze_powder.png")),
                                setQuestGroup("frost", ResourceLocation.withDefaultNamespace("textures/item/snowball.png")))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("path_of_fire")
                        .name("Path of Fire")
                        .description("Fire answers those who are not afraid of it. Bring me blaze powder.")
                        .questGroup("fire")
                        .task(bringItem(Items.BLAZE_POWDER, 3))
                        .reward(item(Items.FIRE_CHARGE, 8))
                        .weight(100)
                        .add()
                    .quest("path_of_frost")
                        .name("Path of Frost")
                        .description("Frost rewards patience. Bring me ice that has not melted.")
                        .questGroup("frost")
                        .task(bringItem(Items.ICE, 3))
                        .reward(item(Items.PACKED_ICE, 8))
                        .weight(100)
                        .add()
                .build();
    }

    private void addQuestLineExample() {
        createPool("example_quest_line")
                .tier(1)
                    .quest("choose_a_story")
                        .name("Choose Your Trial")
                        .description("Great trials await. Choose which story you wish to pursue, your choice unlocks its quests.")
                        .task(QuestLineChoiceTask.builder()
                                .line("wither_story",
                                        Component.literal("Trial of the Wither"),
                                        Component.literal("Summon the Wither and defeat it."),
                                        ResourceLocation.withDefaultNamespace("textures/item/nether_star.png"))
                                .line("ender_dragon_story",
                                        Component.literal("Trial of the Ender Dragon"),
                                        Component.literal("Journey to the End and slay the dragon itself."),
                                        ResourceLocation.withDefaultNamespace("textures/item/ender_eye.png"))
                                .line("magic_story",
                                        Component.literal("Trial of Magic"),
                                        Component.literal("Prove your skill with arcane spells."),
                                        ResourceLocation.withDefaultNamespace("textures/item/enchanted_book.png"),
                                        "spell_engine")
                                .build())
                        .reward(item(Items.NETHERITE_INGOT, 1))
                        .reward(experience(1000))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("wither_trial_1")
                        .questLine("wither_story")
                        .followQuestOrder(false)
                        .name("Wither Trial I")
                        .description("Gather the skulls needed to summon the Wither.")
                        .task(bringItem(Items.WITHER_SKELETON_SKULL, 3))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                    .quest("dragon_trial_1")
                        .questLine("ender_dragon_story")
                        .followQuestOrder(false)
                        .name("Dragon Trial I")
                        .description("Find the stronghold that leads to the End.")
                        .task(findStructure("minecraft:stronghold"))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                    .quest("magic_trial")
                        .questLine("magic_story")
                        .followQuestOrder(false)
                        .requiredMod("spell_engine")
                        .name("Magic Trial")
                        .description("Cast arcane spells until they feel natural.")
                        .task(spellCastFromSchool(ResourceLocation.fromNamespaceAndPath("spell_power", "arcane"), 10))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("wither_trial_2")
                        .questLine("wither_story")
                        .followQuestOrder(false)
                        .name("Wither Trial II")
                        .description("Summon and defeat the Wither.")
                        .task(entityKill(EntityType.WITHER, 1))
                        .reward(item(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1))
                        .reward(experience(500))
                        .weight(100)
                        .add()
                    .quest("dragon_trial_2")
                        .questLine("ender_dragon_story")
                        .followQuestOrder(false)
                        .name("Dragon Trial II")
                        .description("Slay the Ender Dragon and claim your prize.")
                        .task(entityKill(EntityType.ENDER_DRAGON, 1))
                        .reward(item(Items.DRAGON_HEAD, 1))
                        .reward(experience(500))
                        .weight(100)
                        .add()
                .build();
    }

    private void addModCompatExamples() {
        createPool("example_mod_compat")
                .followOrder(false)
                .tier(1)
                    .quest("spell_engine")
                        .name("Spell Engine: Trials of Magic")
                        .description("Bind, cast and master your spells. Some of these tasks only count if the right spell did the work.")
                        .requiredMod("spell_engine")
                        .task(spellCastFromSchool(ResourceLocation.fromNamespaceAndPath("spell_power", "arcane"), 5))
                        .task(spellBindTask(2))
                        .task(SpellBindTask.builder()
                                .spellIds(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))
                                .build())
                        .task(spellPoolCompleteTask(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost")))
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .inSpellId(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))
                                .build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .inSpellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost"))
                                .build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .inSpellSchool(ResourceLocation.fromNamespaceAndPath("spell_power", "arcane"))
                                .build())
                        .task(DealDamageAmountTask.builder()
                                .amount(50)
                                .inSpellId(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))
                                .build())
                        .task(DoHealingAmountTask.builder()
                                .amount(30)
                                .inSpellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost"))
                                .build())
                        .task(ApplyStatusEffectTask.builder()
                                .effectId(ResourceLocation.fromNamespaceAndPath("wizards", "frozen"))
                                .amount(2)
                                .inSpellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost"))
                                .build())
                        .reward(SpellScrollReward.builder()
                                .pool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_scroll/frost"))
                                .tierRange(1, 3)
                                .build())
                        .reward(experience(300))
                        .rewardChoicePool(1,
                                SpellBindReward.builder()
                                        .spellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/fire"))
                                        .restrictionItemTag("rpg_series:weapon_type/damage_staff")
                                        .maxSpellCap(3)
                                        .build(),
                                spellBind(ResourceLocation.fromNamespaceAndPath("wizards", "fireball")),
                                enhanceEquipment(
                                        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET),
                                        spellBind(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("dungeon_difficulty")
                        .name("Dungeon Difficulty: Into the Deep")
                        .description("Only places and monsters of power level 5 or higher count. The reward is worth it.")
                        .requiredMod("dungeon_difficulty")
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(3)
                                .minPowerLevel(5)
                                .build())
                        .task(findStructure("minecraft:ancient_city", 10000, 5))
                        .task(VisitBiomeTask.builder()
                                .biomeId(ResourceLocation.withDefaultNamespace("deep_dark"))
                                .amount(1)
                                .minPowerLevel(5)
                                .build())
                        .reward(ItemReward.builder().item(Items.DIAMOND_SWORD)
                                .addFunction(new SetPowerLevelFunction(5))
                                .build())
                        .reward(enhanceItemRestricted(ItemTags.SWORDS, repairItem(), increasePowerLevel(3, 10)))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("puffish_skills")
                        .name("Pufferfish's Skills: Study Time")
                        .description("A good book teaches you more than you think.")
                        .requiredMod("puffish_skills")
                        .task(bringItem(Items.BOOK, 1))
                        .reward(skillExperience(
                                ResourceLocation.fromNamespaceAndPath("skill_tree_rpgs", "class_skills"), 200,
                                ResourceLocation.fromNamespaceAndPath("skill_tree_rpgs", "textures/gui/icon.png")))
                        .reward(skillLevel(
                                ResourceLocation.fromNamespaceAndPath("skill_tree_rpgs", "class_skills"), 1,
                                ResourceLocation.fromNamespaceAndPath("skill_tree_rpgs", "textures/gui/icon.png")))
                        .weight(100)
                        .add()
                .tier(4)
                    .quest("levelz")
                        .name("LevelZ: From Mine to Forge")
                        .description("You know how to mine. Bring me a pickaxe and I will teach you how to forge.")
                        .requiredMod("levelz")
                        .requirement(hasLevelZSkill("mining", 1))
                        .task(bringItem(Items.IRON_PICKAXE, 1))
                        .reward(levelZSkillLevel("smithing", 2))
                        .weight(100)
                        .add()
                .tier(5)
                    .quest("enchant_limiter")
                        .name("Enchant Limiter: Room for More")
                        .description("With enough lapis, an item can hold more enchantments than usual.")
                        .requiredMod("enchant_limiter")
                        .task(bringItem(Items.LAPIS_LAZULI, 3))
                        .reward(increaseEnchantSlots(1, 6))
                        .weight(100)
                        .add()
                .build();
    }

    private void addPresentationExample() {
        LangEntries.add("quest.quest_api.example_presentation.available",
                "Got some cobblestone work for you, {player_name}, if you're up for it.");
        LangEntries.add("quest.quest_api.example_presentation.finished",
                "You're back! Let's get you paid for that cobblestone.");

        createPool("example_presentation")
                .tier(1)
                    .quest("custom_look")
                        .name("Set in Stone")
                        .description("{entity_name} needs {amount} cobblestone. This quest has its own marker, sounds and speech.")
                        .task(mineBlock(Blocks.COBBLESTONE, 5))
                        .reward(experience(50))
                        .weight(100)
                        .overworldAvailableTextOverride(Component.translatable("quest.quest_api.example_presentation.available"))
                        .overworldFinishedTextOverride(Component.translatable("quest.quest_api.example_presentation.finished"))
                        .markerTextureOverride(new MarkerTextureOverrides(
                                Optional.of(QuestAPI.id("textures/gui/marker/quest_green.png")),
                                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()))
                        .acceptQuestSoundOverride(ResourceLocation.withDefaultNamespace("entity.experience_orb.pickup"))
                        .finishQuestSoundOverride(ResourceLocation.withDefaultNamespace("ui.toast.challenge_complete"))
                        .add()
                .build();
    }
}
