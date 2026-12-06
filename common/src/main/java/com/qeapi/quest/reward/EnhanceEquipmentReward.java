package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

// Applies its operations straight to what the player currently wears or holds.
// A spell_bind operation lands on one item only: the one picked in the GUI, or the first matching slot
// when there is no pick (reward choice pools, direct API completion).
public record EnhanceEquipmentReward(List<EnhanceOperation> operations, List<EquipmentSlot> slots,
                                      Optional<TagKey<Item>> restrictionItemTag,
                                      Optional<ResourceLocation> textureOverrideId) implements QuestReward, OperationBundleReward, TargetItemReward {

    public static final List<EquipmentSlot> DEFAULT_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);

    private static final Codec<EquipmentSlot> SLOT_CODEC = EquipmentSlot.CODEC.validate(slot ->
            slot == EquipmentSlot.BODY
                    ? DataResult.error(() -> "The body slot is not supported by enhance_equipment")
                    : DataResult.success(slot));

    public static final MapCodec<EnhanceEquipmentReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    EnhanceOperation.CODEC.listOf().fieldOf("operations").forGetter(EnhanceEquipmentReward::operations),
                    SLOT_CODEC.listOf().optionalFieldOf("slots", DEFAULT_SLOTS).forGetter(EnhanceEquipmentReward::slots),
                    TagKey.codec(Registries.ITEM).optionalFieldOf("restriction_item_tag").forGetter(EnhanceEquipmentReward::restrictionItemTag),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(EnhanceEquipmentReward::textureOverrideId)
            ).apply(instance, EnhanceEquipmentReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return QuestAPI.id("enhance_equipment");
    }

    @Override
    public void grant(ServerPlayer player) {
        apply(player, null);
    }

    @Override
    public void applyToTarget(ServerPlayer player, ItemStack stack) {
        apply(player, stack);
    }

    @Override
    public boolean usesPicker() {
        return operations.stream().anyMatch(op -> op instanceof SpellBindReward);
    }

    @Override
    public boolean targetOptional() {
        return true;
    }

    @Override
    public boolean allowsSlot(Player player, int slot) {
        for (EquipmentSlot equipmentSlot : slots) {
            if (inventorySlot(player, equipmentSlot) == slot) return true;
        }
        return false;
    }

    @Override
    public boolean isValidTarget(Level level, ItemStack stack) {
        if (stack.isEmpty() || !matchesRestriction(stack)) return false;
        for (EnhanceOperation op : operations) {
            if (op instanceof SpellBindReward && op.isValidTarget(level, stack)) return true;
        }
        return false;
    }

    private static int inventorySlot(Player player, EquipmentSlot slot) {
        return switch (slot.getType()) {
            case HAND -> slot == EquipmentSlot.MAINHAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
            case HUMANOID_ARMOR -> player.getInventory().items.size() + slot.getIndex();
            default -> -1;
        };
    }

    private boolean matchesRestriction(ItemStack stack) {
        return restrictionItemTag.isEmpty() || stack.is(restrictionItemTag.get());
    }

    // bindTarget: the item that gets the spell_bind operations, or null for the first matching slot
    private void apply(ServerPlayer player, ItemStack bindTarget) {
        boolean[] spellBound = new boolean[operations.size()];
        boolean anyApplied = false;

        if (bindTarget != null && !bindTarget.isEmpty()) {
            for (int i = 0; i < operations.size(); i++) {
                EnhanceOperation op = operations.get(i);
                if (!(op instanceof SpellBindReward)) continue;
                spellBound[i] = true;
                if (!op.isValidTarget(player.level(), bindTarget)) continue;
                if (applyOperation(op, player, bindTarget)) anyApplied = true;
            }
        }

        List<ItemStack> skippedHandItems = new java.util.ArrayList<>();
        for (EquipmentSlot slot : slots) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            boolean isHand = slot.getType() == EquipmentSlot.Type.HAND;
            if (!matchesRestriction(stack)) {
                if (isHand && stack != bindTarget) skippedHandItems.add(stack);
                continue;
            }
            boolean slotApplied = false;

            for (int i = 0; i < operations.size(); i++) {
                EnhanceOperation op = operations.get(i);
                boolean isSpellBind = op instanceof SpellBindReward;
                if (isSpellBind && spellBound[i]) continue;
                if (!op.isValidTarget(player.level(), stack)) continue;

                if (!applyOperation(op, player, stack)) continue;
                anyApplied = true;
                slotApplied = true;
                if (isSpellBind) spellBound[i] = true;
            }
            if (!slotApplied && isHand && stack != bindTarget) skippedHandItems.add(stack);
        }

        if (!anyApplied) {
            player.sendSystemMessage(Component.translatable("message.quest_api.enhance_equipment_nothing"));
        } else {
            // e.g. an ingot or torch in hand next to improved armor - say why the hand item stayed as it was
            for (ItemStack skipped : skippedHandItems) {
                player.sendSystemMessage(Component.translatable("message.quest_api.enhance_equipment_skipped",
                        skipped.getHoverName()));
            }
        }
    }

    private static boolean applyOperation(EnhanceOperation op, ServerPlayer player, ItemStack stack) {
        if (op instanceof SpellBindReward spellBind) {
            return spellBind.bindToTarget(player, stack);
        }
        op.applyToTarget(player, stack);
        return true;
    }

    @Override
    public Component getDisplayText() {
        MutableComponent combined = Component.empty();
        for (int i = 0; i < operations.size(); i++) {
            if (i > 0) combined.append(", ");
            combined.append(operations.get(i).getDisplayText());
        }
        return Component.translatable("reward.quest_api.enhance_equipment", combined);
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }
}
