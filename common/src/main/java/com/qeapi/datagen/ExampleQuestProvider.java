package com.qeapi.datagen;

import com.qeapi.QuestAPI;
import com.qeapi.data.EntityMatchPredicate;
import com.qeapi.data.EntitySpawnTemplate;
import com.qeapi.data.ItemMatchPredicate;
import com.qeapi.data.MarkerTextureOverrides;
import com.qeapi.data.VillagerFilterData;
import com.qeapi.item.QuestItemDefinition;
import com.qeapi.quest.reward.ItemReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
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
        createPool("apprentice_basics")
                .tier(1)
                    .quest("test")
                        .name("Apprentice Basics")
                        .description("Test - eat a golden apple, brew a potion, mine {amount} oak logs, and travel {amount_1} blocks.")
                        .task(itemUsed(Items.GOLDEN_APPLE, 5))
                        .task(brewPotion(Potions.SWIFTNESS.value(), 3))
                        .task(mineBlock(Blocks.OAK_LOG, 3))
                        .task(blocksTraveled(500))
                        .reward(item(Items.ENCHANTED_GOLDEN_APPLE, 1))
                        .reward(statusEffect(MobEffects.REGENERATION, 60 * 20, 2))
                        .reward(experience(150))
                        .rewardChoicePool(1,
                                item(Items.DIAMOND, 2),
                                item(Items.EMERALD, 6),
                                statusEffect(MobEffects.LUCK, 300 * 20, 0))
                        .acceptQuestSoundOverride(ResourceLocation.withDefaultNamespace("entity.experience_orb.pickup"))
                        .finishQuestSoundOverride(ResourceLocation.withDefaultNamespace("ui.toast.challenge_complete"))
                        .weight(100)
                        .add()
                .build();

        createPool("craft_and_repair")
                .tier(1)
                    .quest("test")
                        .name("Craft and Repair")
                        .description("Test - craft a crafting table, smith an item, repair one at an anvil, and enchant one.")
                        .task(crafting(Items.CRAFTING_TABLE, 1))
                        .task(smithing(1))
                        .task(anvilRepair(1))
                        .task(enchanting(1))
                        .reward(item(Items.LAPIS_LAZULI, 8))
                        .reward(enchantRandomly(2))
                        .reward(enchantSpecific("minecraft:sharpness", 3))
                        .reward(experience(100))
                        .weight(100)
                        .add()
                .build();

        createPool("field_skills")
                .tier(1)
                    .quest("test")
                        .name("Field Skills")
                        .description("Test - catch {amount_0} fish, harvest {amount_1} crops, poison another entity, and heal 50 health.")
                        .task(fishing(5))
                        .task(harvestCrops(10))
                        .task(ApplyStatusEffectTask.builder()
                                .effectId(ResourceLocation.withDefaultNamespace("poison"))
                                .amount(3)
                                .target(ApplyStatusEffectTask.Target.OTHERS)
                                .build())
                        .task(DoHealingAmountTask.builder()
                                .amount(50)
                                .healTarget(DoHealingAmountTask.HealTarget.EITHER)
                                .build())
                        .reward(item(Items.BREAD, 8))
                        .reward(experience(100))
                        .weight(100)
                        .add()
                .build();

        createPool("monster_hunter_trials")
                .tier(1)
                    .quest("test")
                        .name("Monster Hunter Trials")
                        .description("Test - kill a zombie while holding a diamond sword (target needs 15+ max health), then deal 100 total damage to zombies.")
                        .requirement(hasLevel(20))
                        .requirement(hasItem(Items.DIAMOND_SWORD, 1))
                        .requirement(hasAdvancement("minecraft:adventure/kill_a_mob"))
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(1)
                                .requiredItemId(Items.DIAMOND_SWORD)
                                .minAttributeValue(15.0)
                                .build())
                        .task(DealDamageAmountTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(100)
                                .build())
                        .reward(ItemReward.builder().item(Items.DIAMOND_SWORD)
                                .addFunction(new SetEnchantmentsFunction(List.of(
                                        new SetEnchantmentsFunction.EnchantmentEntry(
                                                Enchantments.SHARPNESS.location(), 5),
                                        new SetEnchantmentsFunction.EnchantmentEntry(
                                                Enchantments.UNBREAKING.location(), 3),
                                        new SetEnchantmentsFunction.EnchantmentEntry(
                                                Enchantments.FIRE_ASPECT.location(), 2)
                                ), true))
                                .addFunction(new SetNameFunction(Component.literal("Legendary Blade")
                                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)))
                                .addFunction(new SetLoreFunction(List.of(
                                        Component.literal("Forged in dragon fire").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                                        Component.literal("The blade of heroes").withStyle(ChatFormatting.DARK_PURPLE)
                                )))
                                .build())
                        .reward(command(
                                "title {player} title {\"text\":\"Wither Hunter!\",\"color\":\"dark_purple\"}",
                                "Title: Wither Hunter"))
                        .reward(lootTable("minecraft:chests/simple_dungeon"))
                        .reward(experience(500))
                        .weight(100)
                        .add()
                .build();

        createPool("filter_showcase")
                .tier(1)
                    .quest("test")
                        .name("Filter Showcase")
                        .description("Test - entity_kill filters: undead in a forest biome, piglins in the Nether, a skeleton from range, a zombie via explosion.")
                        .task(EntityKillTask.builder()
                                .entityTag(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace("undead")))
                                .amount(2)
                                .inBiomeTag(TagKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("is_forest")))
                                .build())
                        .task(entityKillInDimension(EntityType.PIGLIN, 5, "minecraft:the_nether"))
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("skeleton"))
                                .amount(1)
                                .minRange(40)
                                .build())
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(3)
                                .damageTypes(ResourceLocation.withDefaultNamespace("explosion"),
                                        ResourceLocation.withDefaultNamespace("player_explosion"))
                                .build())
                        .reward(advancement("minecraft:adventure/kill_a_mob"))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .build();

        createPool("dungeon_delver")
                .tier(1)
                    .quest("test")
                        .name("Dungeon Delver")
                        .description("{entity_name} heard rumors of a mineshaft at least power level 2 nearby - bring back proof you found it.")
                        .requirement(hasLevel(3))
                        .requiredMod("dungeon_difficulty")
                        .task(findStructureWithMap("minecraft:mineshaft", 10000).withMinPowerLevel(2))
                        .reward(item(Items.IRON_PICKAXE, 1))
                        .reward(item(Items.TORCH, 32))
                        .reward(mapToStructure("minecraft:mineshaft", 10000))
                        .reward(teleportToStructure("minecraft:mineshaft", 10000))
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();

        createPool("biome_tracker")
                .tier(1)
                    .quest("test")
                        .name("Biome Tracker")
                        .description("Test - bring a compass, then visit both the Desert and the Jungle.")
                        .task(bringItem(Items.COMPASS, 1))
                        .task(VisitBiomeTask.builder()
                                .biomeIds("minecraft:desert", "minecraft:jungle")
                                .amount(2)
                                .build())
                        .reward(experience(100))
                        .rewardChoicePool(1,
                                teleportToBiome("minecraft:desert"),
                                teleportToCoordinates(0, 100, 0))
                        .weight(100)
                        .add()
                .build();

        createPool("allay_delivery")
                .tier(1)
                    .quest("test")
                        .name("Cake for the Allay")
                        .description("Test - deliver_item targeting: resolves to exactly one nearby Allay at accept time, even with several around; bring it a cake. An Allay is conjured if none is nearby.")
                        .task(DeliverItemTask.builder().item(Items.CAKE).amount(1)
                                .targetEntityId("minecraft:allay").spawnEntity(60, null).build())
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();

        createPool("raid_hero")
                .tier(1)
                    .quest("test")
                        .name("Raid Hero")
                        .description("Test - win a raid at raid omen level 2 or higher.")
                        .task(raidComplete(1, 2))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .build();

        createPool("trial_spawner_hero")
                .tier(1)
                    .quest("test")
                        .name("Trial Spawner Hero")
                        .description("Test - clear an Ominous trial spawner's wave.")
                        .task(trialSpawnerComplete(1, true))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .build();

        QuestItemDefinition testHammer = questItem(
                ResourceLocation.fromNamespaceAndPath("quest_api", "item/test_hammer"),
                1001, "Smith's Test Hammer");
        QuestItemDefinition piglinTrophy = questItem(
                ResourceLocation.withDefaultNamespace("item/gold_ingot"),
                1002, "Piglin Bastion Trophy");
        QuestItemDefinition fortressRelic = questItem(
                ResourceLocation.withDefaultNamespace("item/blaze_rod"),
                1003, "Fortress Relic");
        QuestItemDefinition minersLocket = questItem(
                ResourceLocation.withDefaultNamespace("item/amethyst_shard"),
                1004, "Miner's Locket");
        QuestItemDefinition anglersCharm = questItem(
                ResourceLocation.withDefaultNamespace("item/prismarine_shard"),
                1005, "Angler's Charm");
        QuestItemDefinition farmersBounty = questItem(
                ResourceLocation.withDefaultNamespace("item/wheat"),
                1006, "Farmer's Bounty");

        createPool("treasure_hunter_trials")
                .tier(1)
                    .quest("test")
                        .name("Treasure Hunter Trials")
                        .description("Test - conditional_drop targeting: a pillager outpost hammer (mob_drop_filters), a bastion trophy (loot_table_ids), a fortress relic (chest_in_structures), a miner's locket (loot_table_ids on a block table), an angler's charm (loot_table_ids on a fishing table), a farmer's bounty (loot_table_ids on a crop table).")
                        .task(ConditionalDropTask.builder()
                                .questItem(testHammer)
                                .amount(1)
                                .entityId(ResourceLocation.withDefaultNamespace("pillager"))
                                .inStructure("minecraft:pillager_outpost")
                                .mobDropChance(0.5)
                                .build())
                        .task(bringItemQuestItem(testHammer, 1))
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
                        .task(ConditionalDropTask.builder()
                                .questItem(anglersCharm)
                                .amount(1)
                                .lootTableIds("minecraft:gameplay/fishing")
                                .chestDropChance(0.2)
                                .build())
                        .task(bringItemQuestItem(anglersCharm, 1))
                        .task(ConditionalDropTask.builder()
                                .questItem(farmersBounty)
                                .amount(1)
                                .lootTableIds("minecraft:blocks/wheat")
                                .chestDropChance(0.2)
                                .build())
                        .task(bringItemQuestItem(farmersBounty, 1))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                .build();

        createPool("wizard_paths")

                .tier(1)
                    .quest("wizard_root")
                        .name("Wizard Path Root")
                        .description("Every apprentice must choose a discipline. Bring us 3 books to begin your training, then pick your path.")
                        .task(bringItem(Items.BOOK, 3))
                        .reward(experience(100))
                        .rewardChoicePoolOptions(1,
                                RewardChoicePool.Option.of(setQuestGroup("fire",
                                        ResourceLocation.withDefaultNamespace("textures/item/blaze_powder.png"))),
                                RewardChoicePool.Option.of(setQuestGroup("frost",
                                        ResourceLocation.withDefaultNamespace("textures/item/snowball.png"))),
                                new RewardChoicePool.Option(setQuestGroup("water",
                                        ResourceLocation.withDefaultNamespace("textures/item/heart_of_the_sea.png")),
                                        Optional.of("elemental_wizards_rpg")),
                                new RewardChoicePool.Option(setQuestGroup("earth",
                                        ResourceLocation.withDefaultNamespace("textures/item/clay_ball.png")),
                                        Optional.of("elemental_wizards_rpg")))
                        .weight(100)
                        .add()

                .tier(2)
                    .quest("fire_path")
                        .name("Fire Path")
                        .description("Quest Path Testing")
                        .questGroup("fire")
                        .task(bringItem(Items.BLAZE_POWDER, 3))
                        .reward(item(Items.FIRE_CHARGE, 8))
                        .weight(100)
                        .add()
                    .quest("frost_path")
                        .name("Frost Path")
                        .description("Quest Path Testing")
                        .questGroup("frost")
                        .task(bringItem(Items.ICE, 3))
                        .reward(item(Items.PACKED_ICE, 8))
                        .weight(100)
                        .add()
                    .quest("water_path")
                        .name("Water Path")
                        .description("Quest Path Testing")
                        .questGroup("water")
                        .requiredMod("elemental_wizards_rpg")
                        .task(bringItem(Items.PRISMARINE_CRYSTALS, 3))
                        .reward(item(Items.PRISMARINE_SHARD, 8))
                        .weight(100)
                        .add()
                    .quest("earth_path")
                        .name("Earth Path")
                        .description("Quest Path Testing")
                        .questGroup("earth")
                        .requiredMod("elemental_wizards_rpg")
                        .task(bringItem(Items.EMERALD, 3))
                        .reward(item(Items.RAW_IRON, 8))
                        .weight(100)
                        .add()

                .build();

        createPool("ordered_tasks_test")
                .tier(1)
                    .quest("test")
                        .name("Ordered Tasks")
                        .description("Test - mine {amount} oak logs, then kill {amount_1} zombies, then bring {amount_2} iron ingot.")
                        .ordered()
                        .task(mineBlock(Blocks.OAK_LOG, 3))
                        .task(entityKill(EntityType.ZOMBIE, 2))
                        .task(bringItem(Items.IRON_INGOT, 1))
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();

        createPool("staged_tasks_test")
                .tier(1)
                    .quest("test")
                        .name("Staged Expedition")
                        .description("Test - enter the Nether, then visit {amount_1} Nether biomes and kill a ghast, then find a fortress and kill a blaze or a wither skeleton, then bring {amount_6} blaze rod.")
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

        createPool("task_choice_group_test")
                .tier(1)
                    .quest("test")
                        .name("Either Ingot")
                        .description("Test - bring {amount} iron ingot OR {amount_1} gold ingot.")
                        .task(BringItemTask.builder().item(Items.IRON_INGOT).amount(1).choiceGroup("ingot").build())
                        .task(BringItemTask.builder().item(Items.GOLD_INGOT).amount(1).choiceGroup("ingot").build())
                        .reward(experience(100))
                        .weight(100)
                        .add()
                .build();

        createPool("optional_elements")
                .tier(1)
                    .quest("missing_mod")
                        .name("Optional Elements")
                        .description("Test - parts that need a missing mod are left out, the quest still works.")
                        .task(bringItem(Items.OAK_LOG, 4))
                        .task(bringItem(Items.DIAMOND, 64), "missing_test_mod")
                        .requirement(hasLevel(100), "missing_test_mod")
                        .reward(experience(50))
                        .reward(item("minecraft:nether_star", 1), "missing_test_mod")
                        .reward(enhanceItem(repairItem(), increasePowerLevel(1, 2)))
                        .add()
                .tier(2)
                    .quest("random_books")
                        .name("Enchanted Books")
                        .description("Test - bring {amount} paper for a random enchanted book and a Mending book.")
                        .task(bringItem(Items.PAPER, 4))
                        .reward(com.qeapi.quest.reward.ItemReward.builder().item(Items.BOOK).amount(1)
                                .addFunction(new com.qeapi.quest.reward.function.RandomEnchantmentFunction(2, false)).build())
                        .reward(com.qeapi.quest.reward.ItemReward.builder().item(Items.BOOK).amount(1)
                                .addFunction(new com.qeapi.quest.reward.function.SetEnchantmentsFunction(
                                        java.util.List.of(new com.qeapi.quest.reward.function.SetEnchantmentsFunction.EnchantmentEntry(
                                                ResourceLocation.withDefaultNamespace("mending"), 1)), true)).build())
                        .add()
                .tier(3)
                    .quest("any_wool")
                        .name("Any Wool")
                        .description("Test - bring {amount} wool of any color.")
                        .task(bringItemTag(net.minecraft.tags.ItemTags.WOOL, 8))
                        .reward(mapToRandomStructure(6000, "minecraft:trail_ruins", "minecraft:shipwreck",
                                "minecraft:ruined_portal", "minecraft:igloo"))
                        .reward(mapToStructureTag(net.minecraft.tags.StructureTags.ON_TRIAL_CHAMBERS_MAPS, 6000))
                        .add()
                .build();

        createPool("locked_tier_test")
                .tier(1)
                    .quest("step_one")
                        .name("Locked Test - Step 1")
                        .description("Test - bring {amount} oak logs to unlock step 2.")
                        .task(bringItem(Items.OAK_LOG, 4))
                        .reward(experience(50))
                        .weight(100)
                        .add()
                .tier(2)
                    .quest("step_two")
                        .name("Locked Test - Step 2")
                        .description("Test - bring {amount} iron ingots to unlock step 3.")
                        .task(bringItem(Items.IRON_INGOT, 4))
                        .reward(experience(75))
                        .weight(100)
                        .add()
                .tier(3)
                    .quest("step_three")
                        .name("Locked Test - Step 3")
                        .description("Test - bring {amount} diamonds.")
                        .task(bringItem(Items.DIAMOND, 2))
                        .reward(experience(150))
                        .weight(100)
                        .add()
                .build();

        createPool("pool_behavior_test")
                .tier(1)
                    .quest("dirt")
                        .name("Pool Test - Dirt")
                        .description("Test - bring {amount} dirt.")
                        .task(bringItem(Items.DIRT, 4))
                        .reward(experience(20))
                        .repeatAfterDays(2)
                        .add()
                    .quest("cobblestone")
                        .name("Pool Test - Cobblestone")
                        .description("Test - bring {amount} cobblestone.")
                        .task(bringItem(Items.COBBLESTONE, 4))
                        .reward(experience(20))
                        .repeatAfterDays(2)
                        .add()
                    .quest("sand")
                        .name("Pool Test - Sand")
                        .description("Test - bring {amount} sand.")
                        .task(bringItem(Items.SAND, 4))
                        .reward(experience(20))
                        .repeatAfterDays(2)
                        .add()
                .tier(2)
                    .quest("oak_log")
                        .name("Pool Test - Oak Logs")
                        .description("Test - bring {amount} oak logs.")
                        .task(bringItem(Items.OAK_LOG, 4))
                        .reward(experience(40))
                        .repeatAfterDays(2)
                        .add()
                    .quest("coal")
                        .name("Pool Test - Coal")
                        .description("Test - bring {amount} coal.")
                        .task(bringItem(Items.COAL, 4))
                        .reward(experience(40))
                        .repeatAfterDays(2)
                        .add()
                .tier(3)
                    .quest("iron")
                        .name("Pool Test - Iron (locked)")
                        .description("Test - bring {amount} iron ingots. Stays locked until tier 1 and 2 are done.")
                        .task(bringItem(Items.IRON_INGOT, 4))
                        .reward(experience(80))
                        .followQuestOrder(true)
                        .add()
                .build();

        createPool("village_elder")
                .tier(1)
                    .quest("request")
                        .name("Village Elder's Request")
                        .description("Bring {amount} emerald to the elder.")
                        .requirement(completedPools("quest_api:optional_elements", "quest_api:locked_tier_test"))
                        .task(bringItem(Items.EMERALD, 1))
                        .reward(experience(200))
                        .weight(100)
                        .add()
                .build();

        createPool("epic_monster_story")
                .tier(1)
                    .quest("adventurers_task")
                        .name("Adventurer's First Task")
                        .description("Prove yourself worthy before the trials ahead - thin out this local zombie horde.")
                        .task(entityKill(EntityType.ZOMBIE, 5))
                        .reward(experience(100))
                        .weight(100)
                        .add()

                .tier(2)
                    .quest("quest_lines_root")
                        .name("Epic Monster Story Quest Lines")
                        .description("Two legendary foes await. Choose which story you wish to pursue - your choice unlocks that story's trials below.")
                        .task(QuestLineChoiceTask.builder()
                                .line("wither_story",
                                        Component.literal("Trial of the Wither"),
                                        Component.literal("Hunt down the Wither and prove your mastery over the undead."),
                                        ResourceLocation.fromNamespaceAndPath("quest_api", "textures/gui/icons/tasks/find_structure_default.png"))
                                .line("ender_dragon_story",
                                        Component.literal("Trial of the Ender Dragon"),
                                        Component.literal("Journey to the End and slay the dragon itself."),
                                        ResourceLocation.fromNamespaceAndPath("quest_api", "textures/gui/icons/tasks/travel.png"),
                                        "dungeon_difficulty")
                                .build())
                        .reward(item(Items.NETHERITE_INGOT, 1))
                        .reward(experience(1000))
                        .weight(100)
                        .add()

                .tier(3)
                    .quest("wither_trial_1")
                        .questLine("wither_story")
                        .followQuestOrder(false)
                        .name("Wither Trial I")
                        .description("Gather the components needed to summon the Wither.")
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

                .tier(4)
                    .quest("wither_trial_2")
                        .questLine("wither_story")
                        .followQuestOrder(false)
                        .name("Wither Trial II")
                        .description("Summon and defeat the Wither.")
                        .task(entityKill(EntityType.WITHER, 1))
                        .reward(item(Items.NETHER_STAR, 1))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                    .quest("dragon_trial_2")
                        .questLine("ender_dragon_story")
                        .followQuestOrder(false)
                        .name("Dragon Trial II")
                        .description("Fight your way through the End and thin out its endermen.")
                        .task(entityKill(EntityType.ENDERMAN, 10))
                        .reward(experience(300))
                        .weight(100)
                        .add()

                .tier(5)
                    .quest("wither_trial_3")
                        .questLine("wither_story")
                        .followQuestOrder(false)
                        .name("Wither Trial III")
                        .description("Bring back proof of your victory over the Wither.")
                        .task(bringItem(Items.NETHER_STAR, 1))
                        .reward(item(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1))
                        .reward(experience(500))
                        .weight(100)
                        .add()
                    .quest("dragon_trial_3")
                        .questLine("ender_dragon_story")
                        .followQuestOrder(false)
                        .name("Dragon Trial III")
                        .description("Slay the Ender Dragon and claim your prize.")
                        .task(entityKill(EntityType.ENDER_DRAGON, 1))
                        .reward(item(Items.DRAGON_EGG, 1))
                        .reward(experience(500))
                        .weight(100)
                        .add()

                .build();

        createPool("spell_engine_trials")
                .tier(1)
                    .quest("test")
                        .name("Spell Engine Trials")
                        .description("Test - Spell Engine: cast an Arcane spell, bind 2 spells, complete the Frost pool, kill zombies attributed to a specific spell/pool/school, deal/heal damage attributed to a spell, and freeze an entity with a Frost spell.")
                        .requiredMod("spell_engine")
                        .task(spellCastFromSchool(ResourceLocation.fromNamespaceAndPath("spell_power", "arcane"), 5))
                        .task(spellBindTask(2))
                        .task(SpellBindTask.builder()
                                .spellIds(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))
                                .build())
                        .task(spellPoolCompleteTask(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost")))
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(2)
                                .inSpellId(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))
                                .build())
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(2)
                                .inSpellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/frost"))
                                .build())
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(2)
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
                        .reward(spellBind(ResourceLocation.fromNamespaceAndPath("wizards", "fireball")))
                        .reward(experience(300))
                        .weight(100)
                        .add()
                    .quest("random_bind")
                        .name("Spell Engine: Random Spell Bind")
                        .description("Test - spell_bind with spell_pool: binds a random Fire spell the item doesn't have yet. Only damage staves with fewer than 3 spells show up in the picker.")
                        .requiredMod("spell_engine")
                        .task(bringItem(Items.STICK, 1))
                        .reward(SpellBindReward.builder()
                                .spellPool(ResourceLocation.fromNamespaceAndPath("wizards", "spell_book/fire"))
                                .restrictionItemTag("rpg_series:weapon_type/damage_staff")
                                .maxSpellCap(3)
                                .build())
                        .weight(100)
                        .add()
                .build();

        createPool("spell_book_scroll_test")
                .tier(1)
                    .quest("scroll_from_book")
                        .name("Book Scroll")
                        .description("Test - spell_scroll with from_equipped_book: the scroll holds a spell your equipped spell book hasn't bound yet. Without a book, or with everything bound, it is a random spell.")
                        .requiredMod("spell_engine")
                        .task(bringItem(Items.STICK, 1))
                        .reward(spellScrollFromEquippedBook(1, 3))
                        .weight(100)
                        .add()
                .build();

        createPool("puffish_skills_trials")
                .tier(1)
                    .quest("test")
                        .name("Pufferfish's Skills Trials")
                        .description("Test - Pufferfish's Skills XP and level rewards.")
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
                .build();

        createPool("levelz_trials")
                .tier(1)
                    .quest("test")
                        .name("LevelZ Trials")
                        .description("Test - LevelZ skill requirement and reward.")
                        .requiredMod("levelz")
                        .requirement(hasLevelZSkill("mining", 1))
                        .task(bringItem(Items.IRON_PICKAXE, 1))
                        .reward(levelZSkillLevel("smithing", 2))
                        .weight(100)
                        .add()
                .build();

        createPool("dungeon_difficulty_trials")
                .tier(1)
                    .quest("test")
                        .name("Dungeon Difficulty Trials")
                        .description("Test - Dungeon Difficulty: a pre-scaled sword, a sword-only repair+power-level bundle, and min_power_level filters on entity_kill/find_structure/visit_biome.")
                        .requiredMod("dungeon_difficulty")
                        .task(bringItem(Items.DIAMOND_SWORD, 1))
                        .task(EntityKillTask.builder()
                                .entityId(ResourceLocation.withDefaultNamespace("zombie"))
                                .amount(3)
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
                        .reward(enhanceItemRestricted(
                                ItemTags.SWORDS,
                                repairItem(),
                                increasePowerLevel(3, 10)))
                        .weight(100)
                        .add()
                .build();

        createPool("enhance_equipment_test")
                .tier(1)
                    .quest("gear_up")
                        .name("Gear Up")
                        .description("Test - repair and randomly enchant everything you wear or hold, no item picker.")
                        .task(bringItem(Items.IRON_INGOT, 3))
                        .reward(enhanceEquipment(repairItem(), enchantRandomly(2)))
                        .weight(100)
                        .add()
                    .quest("armor_bind")
                        .name("Armor Blessing")
                        .description("Test - equipment reward as a choice option, armor only, binds a spell to the piece you pick.")
                        .requiredMod("spell_engine")
                        .task(bringItem(Items.GOLD_INGOT, 3))
                        .rewardChoicePool(1,
                                item(Items.DIAMOND, 2),
                                enhanceEquipment(
                                        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET),
                                        spellBind(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))))
                        .weight(100)
                        .add()
                    .quest("equipment_bind_pick")
                        .name("Chosen Blessing")
                        .description("Test - repairs everything you wear or hold, binds Fireball to the equipped item you pick. Items that already have Fireball can't be picked.")
                        .requiredMod("spell_engine")
                        .task(bringItem(Items.GOLD_INGOT, 3))
                        .reward(enhanceEquipment(repairItem(),
                                spellBind(ResourceLocation.fromNamespaceAndPath("wizards", "fireball"))))
                        .weight(100)
                        .add()
                .build();

        createPool("pool_target_reward_test")
                .tier(1)
                    .quest("ancient_plating")
                        .name("Ancient Plating")
                        .description("Test - repairs everything you wear, then pick Protection III on one armor piece or +1 power level on all worn armor.")
                        .task(bringItem(Items.IRON_INGOT, 1))
                        .reward(experience(50))
                        .reward(enhanceEquipment(repairItem()))
                        .rewardChoicePool(1,
                                enhanceItemRestricted(ItemTags.ARMOR_ENCHANTABLE, enchantSpecific("minecraft:protection", 3)),
                                enhanceEquipment(
                                        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET),
                                        increasePowerLevel(1, 3)))
                        .weight(100)
                        .add()
                .build();

        createPool("reward_overflow_test")
                .tier(1)
                    .quest("royal_treasury")
                        .name("Royal Treasury")
                        .description("Test - many fixed rewards and three choice groups in one quest, so the reward row has to scroll.")
                        .task(bringItem(Items.DIRT, 1))
                        .reward(experience(100))
                        .reward(item(Items.EMERALD, 16))
                        .reward(item(Items.DIAMOND, 3))
                        .reward(item(Items.GOLDEN_APPLE, 2))
                        .reward(item(Items.ENDER_PEARL, 8))
                        .reward(item(Items.EXPERIENCE_BOTTLE, 12))
                        .reward(statusEffect(MobEffects.REGENERATION, 60 * 20, 1))
                        .reward(lootTable("minecraft:chests/simple_dungeon"))
                        .reward(enhanceItemRestricted(ItemTags.ARMOR_ENCHANTABLE, repairItem()))
                        .rewardChoicePool(1,
                                item(Items.DIAMOND_SWORD, 1),
                                item(Items.BOW, 1),
                                item(Items.TRIDENT, 1))
                        .rewardChoicePool(2,
                                enhanceItemRestricted(ItemTags.ARMOR_ENCHANTABLE, enchantSpecific("minecraft:protection", 3)),
                                enhanceItemRestricted(ItemTags.ARMOR_ENCHANTABLE, enchantSpecific("minecraft:unbreaking", 3)),
                                statusEffect(MobEffects.DAMAGE_BOOST, 60 * 20, 1),
                                experience(250),
                                item(Items.TOTEM_OF_UNDYING, 1))
                        .rewardChoicePool(3,
                                item(Items.IRON_INGOT, 32),
                                item(Items.GOLD_INGOT, 24),
                                item(Items.REDSTONE, 64),
                                item(Items.LAPIS_LAZULI, 48),
                                item(Items.COAL, 64),
                                item(Items.QUARTZ, 40),
                                item(Items.AMETHYST_SHARD, 20),
                                item(Items.COPPER_INGOT, 64))
                        .weight(100)
                        .repeatable()
                        .add()
                .build();

        createPool("enchant_limiter_trials")
                .tier(1)
                    .quest("test")
                        .name("Enchant Limiter Trials")
                        .description("Test - Enchant Limiter slot increase.")
                        .requiredMod("enchant_limiter")
                        .task(bringItem(Items.LAPIS_LAZULI, 3))
                        .reward(increaseEnchantSlots(1, 6))
                        .weight(100)
                        .add()
                .build();

        createPool("daily_shuffle_test")
                .tier(1)
                    .quest("gather_wood")
                        .name("Daily: Gather Wood")
                        .description("Test - shuffle_refreshing_quests, one of three.")
                        .task(mineBlock(Blocks.OAK_LOG, 8))
                        .reward(experience(50))
                        .weight(100)
                        .repeatable()
                        .shuffleRefreshingQuests()
                        .add()
                    .quest("gather_stone")
                        .name("Daily: Gather Stone")
                        .description("Test - shuffle_refreshing_quests, one of three.")
                        .task(mineBlock(Blocks.STONE, 8))
                        .reward(experience(50))
                        .weight(100)
                        .repeatable()
                        .shuffleRefreshingQuests()
                        .add()
                    .quest("bring_apples")
                        .name("Daily: Bring Apples")
                        .description("Test - shuffle_refreshing_quests, one of three.")
                        .task(bringItem(Items.APPLE, 4))
                        .reward(experience(50))
                        .weight(100)
                        .repeatable()
                        .shuffleRefreshingQuests()
                        .add()
                .build();

        LangEntries.add("quest.quest_api.overworld_text_test.available",
                "Got some cobblestone work for you, {player_name}, if you're up for it.");
        LangEntries.add("quest.quest_api.overworld_text_test.finished",
                "You're back! Let's get you paid for that cobblestone.");

        createPool("overworld_text_test")
                .tier(1)
                    .quest("test")
                        .name("Overworld Text Test")
                        .description("Test - overworld_available_text_override and overworld_finished_text_override.")
                        .task(mineBlock(Blocks.COBBLESTONE, 5))
                        .reward(experience(50))
                        .weight(100)
                        .overworldAvailableTextOverride(Component.translatable("quest.quest_api.overworld_text_test.available"))
                        .overworldFinishedTextOverride(Component.translatable("quest.quest_api.overworld_text_test.finished"))
                        .add()
                .build();

        createPool("quest_marker_texture_test")
                .tier(1)
                    .quest("test")
                        .name("Marker Texture Test")
                        .description("Test - quest_marker_texture_override. This quest's marker should show green instead of red while available.")
                        .task(mineBlock(Blocks.COBBLESTONE, 5))
                        .reward(experience(50))
                        .weight(100)
                        .markerTextureOverride(new MarkerTextureOverrides(
                                Optional.of(QuestAPI.id("textures/gui/marker/quest_green.png")),
                                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()))
                        .add()
                .build();

        QuestItemDefinition guardHelm = questItem(
                ResourceLocation.withDefaultNamespace("item/iron_helmet"),
                1007, "Tomb Guard's Helm");

        createPool("predicate_item")
                .tier(1)
                    .quest("test")
                        .name("Predicate: Item Filters")
                        .description("Test - item_predicate: bring an enchanted diamond sword (has_components), then any sword (any_of_tags).")
                        .task(BringItemTask.builder().item(Items.DIAMOND_SWORD).amount(1)
                                .itemPredicate(ItemMatchPredicate.hasComponents("minecraft:enchantments")).build())
                        .task(BringItemTask.builder().item(Items.IRON_SWORD).amount(1)
                                .itemPredicate(new ItemMatchPredicate(List.of(), List.of(ItemTags.SWORDS))).build())
                        .reward(experience(150)).weight(100).add()
                .build();

        createPool("predicate_entity_kill")
                .tier(1)
                    .quest("test")
                        .name("Predicate: Entity Filters")
                        .description("Test - entity_predicate: kill zombies wearing a diamond helmet (equipment_items), zombies named \"Cursed\" with Weakness (custom_name + required_effects), and baby zombies (nbt escape hatch).")
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .entityPredicate(EntityMatchPredicate.equipment("minecraft:diamond_helmet")).build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .entityPredicate(new EntityMatchPredicate(List.of(), List.of(),
                                        List.of(ResourceLocation.withDefaultNamespace("weakness")),
                                        Optional.of("Cursed"), Optional.empty())).build())
                        .task(EntityKillTask.builder().entityId("minecraft:zombie").amount(2)
                                .entityPredicate(EntityMatchPredicate.nbt("{IsBaby:1b}")).build())
                        .reward(experience(200)).weight(100).add()
                .build();

        createPool("predicate_conditional_drop")
                .tier(1)
                    .quest("test")
                        .name("Predicate: Conditional Drop Filters")
                        .description("Test - kill a husk wearing a diamond helmet (entity_predicate on mob_drop_filters) to get the Tomb Guard's Helm, then bring it back.")
                        .task(ConditionalDropTask.builder().questItem(guardHelm).amount(1)
                                .entityId("minecraft:husk")
                                .mobEntityPredicate(EntityMatchPredicate.equipment("minecraft:diamond_helmet"))
                                .build())
                        .task(bringItemQuestItem(guardHelm, 1))
                        .reward(experience(150)).weight(100).add()
                .build();

        createPool("predicate_deliver")
                .tier(1)
                    .quest("spawn_helper")
                        .name("Predicate: Spawn Helper")
                        .description("Test - spawn_entity: an allay is conjured within 120 blocks if none is nearby. Bring it a cake.")
                        .task(DeliverItemTask.builder().item(Items.CAKE).amount(1)
                                .targetEntityId("minecraft:allay").spawnEntity(120, null).build())
                        .reward(experience(150)).weight(100).add()
                    .quest("spawn_at_y")
                        .name("Predicate: Spawn At Y")
                        .description("Test - spawn_entity with spawn_at_y_level: a cow is spawned near y 64. Bring it an apple.")
                        .task(DeliverItemTask.builder().item(Items.APPLE).amount(1)
                                .targetEntityId("minecraft:cow").spawnEntity(80, 64).build())
                        .reward(experience(150)).weight(100).add()
                    .quest("multi_target")
                        .name("Predicate: Multiple Targets")
                        .description("Test - target_count: 3 cows are needed. Cows within 64 blocks are used first, the rest are spawned at different spots. Hand each one a hay bale, every delivery takes one.")
                        .task(DeliverItemTask.builder().item(Items.HAY_BLOCK).amount(1).targetCount(3)
                                .targetEntityId("minecraft:cow").spawnEntity(40, null).build())
                        .reward(experience(150)).weight(100).add()
                    .quest("fail_on_loss")
                        .name("Predicate: Fail On Target Loss")
                        .description("Test - on_target_lost=fail: a cow is spawned; kill it and the quest cancels. Otherwise bring it wheat.")
                        .task(DeliverItemTask.builder().item(Items.WHEAT).amount(1)
                                .targetEntityId("minecraft:cow").spawnEntity(60, null)
                                .onTargetLost(DeliverItemTask.OnTargetLost.FAIL).build())
                        .reward(experience(150)).weight(100).add()
                    .quest("villager_farmer")
                        .name("Predicate: Villager Filter (Farmer)")
                        .description("Test - villager_filter_data: with a farmer villager within 64 blocks it targets that one; otherwise a farmer is spawned. Bring it bread.")
                        .task(DeliverItemTask.builder().item(Items.BREAD).amount(1)
                                .targetEntityId("minecraft:villager")
                                .villagerFilter(VillagerFilterData.professions("minecraft:farmer"))
                                .spawnEntity(60, null).build())
                        .reward(experience(150)).weight(100).add()
                    .quest("villager_librarian")
                        .name("Predicate: Villager Filter (Librarian + Trade Level)")
                        .description("Test - villager_filter_data with biome_ids + trading_level: targets a plains librarian at trade level 2+, otherwise one is spawned. Bring it bread.")
                        .task(DeliverItemTask.builder().item(Items.BREAD).amount(1)
                                .targetEntityId("minecraft:villager")
                                .villagerFilter(VillagerFilterData.professions("minecraft:librarian")
                                        .withBiomes("minecraft:plains").withTradingLevel(2))
                                .spawnEntity(60, null).build())
                        .reward(experience(150)).weight(100).add()
                .build();

        createPool("place_structure_test")
                .tier(1)
                    .quest("structure")
                        .name("Place Structure: Ruined Portal")
                        .description("Test - place_structure: if no ruined portal is within 150 blocks, one is built about that far away. You get a map to it a few seconds after accepting.")
                        .task(FindStructureTask.ofWithMap("minecraft:ruined_portal").withPlacement(150))
                        .reward(experience(150)).weight(100).add()
                    .quest("raw_template")
                        .name("Place Structure: Raw Template")
                        .description("Test - place_structure with a plain .nbt template (minecraft:igloo/top has no structure json). It is built about 120 blocks away, the map follows a few seconds after accepting.")
                        .task(FindStructureTask.ofWithMap("minecraft:igloo/top").withPlacement(120))
                        .reward(experience(150)).weight(100).add()
                .build();

        createPool("spawn_while_active_test")
                .tier(1)
                    .quest("structure")
                        .name("Spawn While Active: Tomb Guardians")
                        .description("Test - spawn_while_active with in_structure: while you are in or near a desert pyramid, up to 4 Tomb Guardians (40 health, diamond sword, golden helmet) appear inside it, one every 4 seconds. They vanish when the task is done or the quest ends.")
                        .task(EntityKillTask.builder().entityId("minecraft:husk").amount(5)
                                .inStructure("minecraft:desert_pyramid").providesMap(true)
                                .spawnWhileActive(80, 4, 24, EntitySpawnTemplate.builder()
                                        .equipment(EquipmentSlot.HEAD, Items.GOLDEN_HELMET)
                                        .equipment(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD)
                                        .customName("Tomb Guardian")
                                        .attribute("minecraft:generic.max_health", 40)
                                        .build())
                                .build())
                        .reward(experience(200)).weight(100).add()
                    .quest("biome")
                        .name("Spawn While Active: Forest Spiders")
                        .description("Test - spawn_while_active with in_biome_tag: while you are in a forest, up to 2 spiders appear around you, one every 3 seconds.")
                        .task(EntityKillTask.builder().entityId("minecraft:spider").amount(4)
                                .inBiomeTag(BiomeTags.IS_FOREST)
                                .spawnWhileActive(60, 2)
                                .build())
                        .reward(experience(150)).weight(100).add()
                    .quest("deliver_template")
                        .name("Spawn While Active: Named Delivery Target")
                        .description("Test - entity_template on deliver_item's spawn_entity: a cow named Berta with 30 health is spawned. Hand her a wheat.")
                        .task(DeliverItemTask.builder().item(Items.WHEAT).amount(1)
                                .targetEntityId("minecraft:cow")
                                .entityPredicate(new EntityMatchPredicate(List.of(), List.of(), List.of(),
                                        Optional.of("Berta"), Optional.empty()))
                                .spawnEntity(40, null, EntitySpawnTemplate.builder()
                                        .customName("Berta")
                                        .attribute("minecraft:generic.max_health", 30)
                                        .build())
                                .build())
                        .reward(experience(150)).weight(100).add()
                .build();
    }
}
