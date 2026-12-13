package com.qeapi.network.packet;

import com.qeapi.component.EntityQuestComponent;
import com.qeapi.network.QENetworking;
import com.qeapi.quest.Quest;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

// activeLine/resolvedLines/claimedRoots/acceptedRoots are the viewed entity's
// PlayerQuestData.LineSelectionState, giver-scoped rather than per-quest (see that record's
// javadoc). The client needs all four to classify a quest_line_choice root in availableQuests as
// unaccepted, pickable, mid-line (activeLine present), or claimable (QuestLineChoiceTask.isResolved
// and not in claimedRoots). activeLine is a 0-or-1-element list rather than an Optional stream
// codec, matching the other three fields' list encoding here.
public record OpenQuestMenuPacket(
        int entityId,
        EntityQuestComponent questComponent,
        List<Quest> availableQuests,
        List<String> activeLine,
        List<String> resolvedLines,
        List<ResourceLocation> claimedRoots,
        List<ResourceLocation> acceptedRoots,
        List<ResourceLocation> lockedQuests,  // tier-locked for this player, computed server-side from the giver's tier_gating
        List<ResourceLocation> notOfferedQuests,  // listed (e.g. for OPs) but not currently offered to this player
        List<String> metRequirements  // requirementKey of every met requirement the client can't check itself
) implements CustomPacketPayload {

    public static final Type<OpenQuestMenuPacket> TYPE = new Type<>(QENetworking.OPEN_QUEST_MENU);

    private record IdLists(List<ResourceLocation> claimedRoots, List<ResourceLocation> acceptedRoots,
                           List<ResourceLocation> lockedQuests, List<ResourceLocation> notOfferedQuests,
                           List<String> metRequirements) {}

    public static String requirementKey(ResourceLocation questId, int requirementIndex) {
        return questId + "#" + requirementIndex;
    }

    // composite() tops out at 6 slots, so the id lists share one.
    private static final StreamCodec<RegistryFriendlyByteBuf, IdLists> ID_LISTS_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), IdLists::claimedRoots,
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), IdLists::acceptedRoots,
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), IdLists::lockedQuests,
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), IdLists::notOfferedQuests,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), IdLists::metRequirements,
                    IdLists::new
            );

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenQuestMenuPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, OpenQuestMenuPacket::entityId,
                    EntityQuestComponent.STREAM_CODEC, OpenQuestMenuPacket::questComponent,
                    Quest.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenQuestMenuPacket::availableQuests,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenQuestMenuPacket::activeLine,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenQuestMenuPacket::resolvedLines,
                    ID_LISTS_CODEC, packet -> new IdLists(packet.claimedRoots(), packet.acceptedRoots(), packet.lockedQuests(),
                            packet.notOfferedQuests(), packet.metRequirements()),
                    (entityId, questComponent, availableQuests, activeLine, resolvedLines, idLists) ->
                            new OpenQuestMenuPacket(entityId, questComponent, availableQuests, activeLine,
                                    resolvedLines, idLists.claimedRoots(), idLists.acceptedRoots(), idLists.lockedQuests(),
                                    idLists.notOfferedQuests(), idLists.metRequirements())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
