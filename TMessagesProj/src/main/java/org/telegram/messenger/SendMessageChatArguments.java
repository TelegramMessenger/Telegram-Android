package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

public class SendMessageChatArguments {
    public static final SendMessageChatArguments EMPTY = new SendMessageChatArguments.Builder().build();

    public final long welcomeMessageChatId;
    public final String quickReplyShortcut;
    public final int quickReplyShortcutId;
    public final long botForumDialogId;
    public final int botForumTopicId;

    private SendMessageChatArguments(Builder builder) {
        this.welcomeMessageChatId = builder.welcomeMessageChatId;
        this.quickReplyShortcut = builder.quickReplyShortcut;
        this.quickReplyShortcutId = builder.quickReplyShortcutId;
        this.botForumDialogId = builder.botForumDialogId;
        this.botForumTopicId = builder.botForumTopicId;
    }

    public static SendMessageChatArguments forBotForumTopic(long dialogId, int topicId) {
        Builder builder = new Builder();
        builder.setBotForumTopic(dialogId, topicId);
        return builder.build();
    }

    public static SendMessageChatArguments forSelectedBotForumTopic(TLRPC.User bot, long dialogId, long topicId) {
        return dialogId > 0 && topicId > 1 && topicId <= Integer.MAX_VALUE && UserObject.isBotForum(bot) && bot.id == dialogId
                ? forBotForumTopic(dialogId, (int) topicId) : EMPTY;
    }

    public boolean hasBotForumTopic() {
        return botForumTopicId != 0;
    }

    public boolean isBotForumTopicFor(long dialogId) {
        return botForumTopicId > 1 && botForumDialogId > 0 && botForumDialogId == dialogId;
    }

    int draftTopicId(long dialogId, int replyTopId) {
        return isBotForumTopicFor(dialogId) ? botForumTopicId : replyTopId;
    }

    public static class Builder {
        private long welcomeMessageChatId;
        private String quickReplyShortcut;
        private int quickReplyShortcutId;
        private long botForumDialogId;
        private int botForumTopicId;

        public void setWelcomeMessageChatId(long welcomeMessageChatId) {
            this.welcomeMessageChatId = welcomeMessageChatId;
        }

        public void setQuickReplyShortcut(String quickReplyShortcut, int quickReplyShortcutId) {
            this.quickReplyShortcut = quickReplyShortcut;
            this.quickReplyShortcutId = quickReplyShortcutId;
        }

        public void setBotForumTopic(long dialogId, int topicId) {
            this.botForumDialogId = dialogId;
            this.botForumTopicId = topicId;
        }

        public SendMessageChatArguments build() {
            return new SendMessageChatArguments(this);
        }
    }
}
