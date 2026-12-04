package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.utils.tlutils.TlUtils;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.HashMap;

public class BotForumHelperTest {
    private static final long BOT_ID = 42;
    private static final int TOPIC_ID = 123;

    private static SendMessageChatArguments selectedTopic(int topicId) {
        SendMessageChatArguments.Builder builder = new SendMessageChatArguments.Builder();
        builder.setBotForumTopic(BOT_ID, topicId);
        return builder.build();
    }

    private static TLRPC.TL_inputPeerUser inputBot() {
        TLRPC.TL_inputPeerUser peer = new TLRPC.TL_inputPeerUser();
        peer.user_id = BOT_ID;
        return peer;
    }

    private static byte[] serialize(TLObject object) {
        SerializedData data = new SerializedData();
        object.serializeToStream(data);
        return data.toByteArray();
    }

    private static TLRPC.TL_inputReplyToMessage decodeReply(TLObject request, int constructor) {
        SerializedData data = new SerializedData(serialize(request));
        assertEquals(constructor, data.readInt32(true));
        assertTrue((data.readInt32(true) & TLObject.FLAG_0) != 0);
        assertEquals(BOT_ID, TLRPC.InputPeer.TLdeserialize(data, data.readInt32(true), true).user_id);
        return (TLRPC.TL_inputReplyToMessage) TLRPC.InputReplyTo.TLdeserialize(data, data.readInt32(true), true);
    }

    @Test
    public void selectedTopicWithoutAReplyRootIsSerializedInTextAndAlbum() {
        TLRPC.TL_messageReplyHeader header = BotForumHelper.resolveTopicReply(selectedTopic(TOPIC_ID), BOT_ID);
        assertNotNull(header);
        assertTrue(header.forum_topic);

        TLRPC.TL_inputPeerUser inputPeer = inputBot();
        TLRPC.TL_messages_sendMessage text = new TLRPC.TL_messages_sendMessage();
        text.peer = inputPeer;
        text.message = "probe";
        TlUtils.setInputReplyToFromSendMessageRequest(text, TlUtils.createMessageReplyAddress(header));
        TLRPC.TL_messages_sendMultiMedia album = new TLRPC.TL_messages_sendMultiMedia();
        album.peer = inputPeer;
        TlUtils.setInputReplyToFromSendMessageRequest(album, TlUtils.createMessageReplyAddress(header));

        for (TLRPC.TL_inputReplyToMessage reply : new TLRPC.TL_inputReplyToMessage[]{
                decodeReply(text, TLRPC.TL_messages_sendMessage.constructor),
                decodeReply(album, TLRPC.TL_messages_sendMultiMedia.constructor)}) {
            assertEquals(TOPIC_ID, reply.reply_to_msg_id);
            assertEquals(0, reply.flags & TLObject.FLAG_0);
        }
    }

    @Test
    public void allAndUnrelatedDialogDoNotSupplyAnImplicitTopicAddress() {
        assertNull(BotForumHelper.resolveTopicReply(SendMessageChatArguments.EMPTY, BOT_ID));
        assertNull(BotForumHelper.resolveTopicReply(selectedTopic(1), BOT_ID));
        assertNull(BotForumHelper.resolveTopicReply(selectedTopic(TOPIC_ID), BOT_ID + 1));
    }

    @Test
    public void explicitReplyRetainsItsMessageIdAndTopOverride() {
        TLRPC.TL_messageReplyHeader explicit = new TLRPC.TL_messageReplyHeader();
        explicit.flags = TLObject.FLAG_4 | TLObject.FLAG_1;
        explicit.reply_to_msg_id = TOPIC_ID + 1;
        explicit.reply_to_top_id = TOPIC_ID;
        TLRPC.TL_inputReplyToMessage reply = TlUtils.createMessageReplyAddress(explicit);
        assertEquals(TOPIC_ID + 1, reply.reply_to_msg_id);
        assertEquals(TOPIC_ID, reply.top_msg_id);
        assertEquals(TLObject.FLAG_0, reply.flags & TLObject.FLAG_0);
    }

    private static TLRPC.TL_messages_forwardMessages newForward() {
        TLRPC.TL_messages_forwardMessages request = new TLRPC.TL_messages_forwardMessages();
        request.from_peer = new TLRPC.TL_inputPeerEmpty();
        request.to_peer = inputBot();
        return request;
    }

    private static int decodeForwardTopic(TLRPC.TL_messages_forwardMessages request) {
        SerializedData data = new SerializedData(serialize(request));
        assertEquals(TLRPC.TL_messages_forwardMessages.constructor, data.readInt32(true));
        int flags = data.readInt32(true);
        assertEquals(TLRPC.TL_inputPeerEmpty.constructor, data.readInt32(true));
        data.readInt32(true); // Vector constructor.
        assertEquals(1, data.readInt32(true));
        assertEquals(567, data.readInt32(true));
        data.readInt32(true);
        assertEquals(1, data.readInt32(true));
        assertEquals(891L, data.readInt64(true));
        assertEquals(BOT_ID, TLRPC.InputPeer.TLdeserialize(data, data.readInt32(true), true).user_id);
        return (flags & TLObject.FLAG_9) != 0 ? data.readInt32(true) : 0;
    }

    @Test
    public void forwardSerializesTheSelectedDestinationAndKeepsAllUnaddressed() {
        TLRPC.TL_messages_forwardMessages forward = newForward();
        forward.id.add(567);
        forward.random_id.add(891L);
        BotForumHelper.applyForwardTopic(forward, selectedTopic(TOPIC_ID).botForumTopicId);
        assertEquals(TOPIC_ID, decodeForwardTopic(forward));
        assertEquals(0, decodeForwardTopic(firstWithoutDestination()));
    }

    private static TLRPC.TL_messages_forwardMessages firstWithoutDestination() {
        TLRPC.TL_messages_forwardMessages all = newForward();
        all.id.add(567);
        all.random_id.add(891L);
        return all;
    }

    @Test
    public void pickerDestinationSelectsItsOwnDraftWithoutAReplyRoot() {
        TLRPC.TL_user bot = new TLRPC.TL_user();
        bot.id = BOT_ID;
        bot.bot_forum_view = true;
        SendMessageChatArguments destination = SendMessageChatArguments.forSelectedBotForumTopic(bot, BOT_ID, TOPIC_ID);
        HashMap<Integer, String> drafts = new HashMap<>();
        drafts.put(0, "All draft");
        drafts.put(TOPIC_ID, "Topic draft");
        drafts.remove(destination.draftTopicId(BOT_ID, 0));
        assertEquals("All draft", drafts.get(0));
        assertNull(drafts.get(TOPIC_ID));
        assertEquals(0, SendMessageChatArguments.EMPTY.draftTopicId(BOT_ID, 0));
        assertNull(BotForumHelper.resolveTopicReply(SendMessageChatArguments.forSelectedBotForumTopic(bot, BOT_ID + 1, TOPIC_ID), BOT_ID + 1));
    }
}
