package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;

public class BotForumTopicRootTest {
    private static final long BOT_ID = 42;
    private static final int TOPIC_ID = 123;

    private static TLRPC.TL_peerUser peer(long userId) {
        TLRPC.TL_peerUser peer = new TLRPC.TL_peerUser();
        peer.user_id = userId;
        return peer;
    }

    private static TLRPC.TL_forumTopic topic() {
        TLRPC.TL_forumTopic topic = new TLRPC.TL_forumTopic();
        topic.id = TOPIC_ID;
        topic.title = "Topic";
        return topic;
    }

    @Test
    public void knownTopicCanBeOpenedWithoutItsCachedStartMessage() {
        TLRPC.TL_forumTopic topic = topic();
        TLRPC.Message root = TopicsController.getBotForumTopicStartMessage(BOT_ID, peer(BOT_ID), topic);
        assertEquals(TOPIC_ID, root.id);
        assertEquals(BOT_ID, root.peer_id.user_id);
        assertTrue(root.action instanceof TLRPC.TL_messageActionTopicCreate);
        assertEquals("Topic", root.action.title);
    }

    @Test
    public void onlyAnExactCachedStartMessageIsReused() {
        TLRPC.TL_forumTopic topic = topic();
        TLRPC.Message cached = new TLRPC.TL_message();
        cached.id = TOPIC_ID;
        cached.peer_id = peer(BOT_ID);
        topic.topicStartMessage = cached;
        assertSame(cached, TopicsController.getBotForumTopicStartMessage(BOT_ID, peer(BOT_ID), topic));

        TLRPC.Message foreign = new TLRPC.TL_message();
        foreign.id = TOPIC_ID;
        foreign.peer_id = peer(BOT_ID + 1);
        topic.topicStartMessage = foreign;
        TLRPC.Message root = TopicsController.getBotForumTopicStartMessage(BOT_ID, peer(BOT_ID), topic);
        assertNotSame(foreign, root);
        assertEquals(BOT_ID, root.peer_id.user_id);
        assertEquals(TOPIC_ID, root.id);
    }
}
