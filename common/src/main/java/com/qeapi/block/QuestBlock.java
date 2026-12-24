package com.qeapi.block;

import com.qeapi.command.QuestCommands;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.event.QuestServerEvents;
import com.qeapi.quest.Quest;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.quest.QuestPool;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Block-world equivalent of {@link com.qeapi.api.QuestEntity} - extend this to make a block that
 * opens the standard quest GUI on right-click. Register the block (and its BlockItem) normally in
 * your own mod, same as any other block; this class only wires up the interaction, persistence and
 * marker rendering plumbing.
 * <p>
 * The quest pool itself lives on the placed block's {@link QuestBlockEntity}, not on this class -
 * see {@link com.qeapi.registry.QEDataComponents#QUEST_POOL} for assigning one per placed instance,
 * or {@code data/<namespace>/block_quest_assignment/} for assigning one to every instance of a block type.
 */
public class QuestBlock extends Block implements EntityBlock {

    public QuestBlock(Properties properties) {
        super(properties);
        QuestBlockEntities.VALID_BLOCKS.add(this);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuestBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof QuestBlockEntity questBlockEntity) {
            questBlockEntity.assignPoolFromPlacement(stack);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // read before super removes the block entity
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof QuestBlockEntity questBlockEntity
                && questBlockEntity.getQuestComponent() != null) {
            QuestServerEvents.cancelQuestsOfGiver(serverLevel, questBlockEntity.getGiverUuid(),
                    Set.copyOf(questBlockEntity.getQuestComponent().activeQuests().keySet()),
                    Component.translatable("message.quest_api.quest_cancelled"));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * Whether this block instance can currently offer quests. Override to add conditions.
     */
    public boolean canProvideQuests(BlockState state, Level level, BlockPos pos) {
        return true;
    }

    /**
     * Whether to show the quest marker above this block.
     */
    public boolean shouldShowQuestMarker(BlockState state, Level level, BlockPos pos) {
        return canProvideQuests(state, level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!(level.getBlockEntity(pos) instanceof QuestBlockEntity questBlockEntity) || !canProvideQuests(state, level, pos)) {
            return InteractionResult.PASS;
        }

        EntityQuestComponent component = questBlockEntity.getQuestComponent();
        if (component == null) {
            return InteractionResult.PASS;
        }

        List<QuestPool> allPools = component.getAllQuestPools();
        if (allPools.isEmpty()) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            int giverId = questBlockEntity.getGiverId();
            Entity giver = QuestBlockGiverAccess.resolveGiver(serverPlayer, giverId);
            if (giver == null) {
                return InteractionResult.PASS;
            }
            try {
                List<Quest> availableQuests = QuestEntityAccess.getVisibleQuests(serverPlayer, giver, component, allPools);
                if (availableQuests.isEmpty()) {
                    return InteractionResult.PASS;
                }
                QuestCommands.openQuestGui(serverPlayer, giverId, component, availableQuests);
            } finally {
                QuestBlockGiverAccess.flushPendingGiver();
            }
        }
        return InteractionResult.SUCCESS;
    }
}
