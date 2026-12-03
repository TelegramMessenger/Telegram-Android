package org.telegram.messenger;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_ephemeral;
import org.telegram.tgnet.tl.TL_phone;

/** Conversation access based on the account's synchronized Telegram contacts and chats. */
public final class RestrictedAccess {
    private RestrictedAccess() {
    }

    public static boolean canAccess(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        if (dialogId == UserConfig.getInstance(account).getClientUserId()) {
            return true; // Saved Messages
        }

        MessagesController controller = MessagesController.getInstance(account);
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return canAccessPeer(account, controller.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId)));
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return canAccessUser(account, controller.getUser(dialogId));
        }
        return DialogObject.isChatDialog(dialogId) && isMember(controller.getChat(-dialogId));
    }

    public static boolean canAccessPeer(int account, TLObject peer) {
        if (peer instanceof TLRPC.User) {
            return canAccess(account, ((TLRPC.User) peer).id);
        }
        if (peer instanceof TLRPC.Chat) {
            return canAccess(account, -((TLRPC.Chat) peer).id);
        }
        if (peer instanceof TLRPC.EncryptedChat) {
            return canAccess(account, ((TLRPC.EncryptedChat) peer).user_id);
        }
        return false;
    }

    public static boolean canAccessInputPeer(int account, TLRPC.InputPeer peer) {
        long dialogId = peer instanceof TLRPC.TL_inputPeerSelf
                ? UserConfig.getInstance(account).getClientUserId() : DialogObject.getPeerDialogId(peer);
        return canAccess(account, dialogId);
    }

    public static boolean canAccessInputUser(int account, TLRPC.InputUser user) {
        return user != null && canAccess(account, user instanceof TLRPC.TL_inputUserSelf
                ? UserConfig.getInstance(account).getClientUserId() : user.user_id);
    }

    // Recheck at dispatch for delayed uploads, retries, and callers outside SendMessagesHelper.
    public static boolean canDispatch(int account, TLObject request) {
        if (request instanceof TLRPC.TL_messages_sendMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendMessage) request).peer);
        } else if (request instanceof TL_ephemeral.TL_sendMessage) {
            return canAccessInputPeer(account, ((TL_ephemeral.TL_sendMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendMedia) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendMedia) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendMultiMedia) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendMultiMedia) request).peer);
        } else if (request instanceof TLRPC.TL_messages_forwardMessages) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_forwardMessages) request).to_peer);
        } else if (request instanceof TLRPC.TL_messages_forwardMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_forwardMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendScheduledMessages) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendScheduledMessages) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendQuickReplyMessages) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendQuickReplyMessages) request).peer);
        } else if (request instanceof TLRPC.TL_messages_editMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_editMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_addPollAnswer) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_addPollAnswer) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendReaction) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendReaction) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendPaidReaction) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendPaidReaction) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendInlineBotResult ||
                request instanceof TLRPC.TL_messages_startBot || request instanceof TLRPC.TL_messages_sendWebViewData) {
            return false;
        } else if (request instanceof TLRPC.TL_messages_sendEncrypted) {
            return canSendEncrypted(account, ((TLRPC.TL_messages_sendEncrypted) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendEncryptedFile) {
            return canSendEncrypted(account, ((TLRPC.TL_messages_sendEncryptedFile) request).peer);
        } else if (request instanceof TL_phone.requestCall) {
            return canAccessInputUser(account, ((TL_phone.requestCall) request).user_id);
        } else if (request instanceof TL_phone.createGroupCall) {
            return canAccessInputPeer(account, ((TL_phone.createGroupCall) request).peer);
        } else if (request instanceof TL_phone.inviteConferenceCallParticipant) {
            return canAccessInputUser(account, ((TL_phone.inviteConferenceCallParticipant) request).user_id);
        } else if (request instanceof TL_phone.inviteToGroupCall) {
            for (TLRPC.InputUser user : ((TL_phone.inviteToGroupCall) request).users) {
                if (!canAccessInputUser(account, user)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean canSendEncrypted(int account, TLRPC.TL_inputEncryptedChat peer) {
        return peer != null && peer.chat_id != 0 && canAccess(account, DialogObject.makeEncryptedDialogId(peer.chat_id));
    }

    private static boolean canAccessUser(int account, TLRPC.User user) {
        return !UserObject.isDeleted(user) && !user.min && !user.bot
                && ContactsController.getInstance(account).isContact(user.id);
    }

    public static boolean isMember(TLRPC.Chat chat) {
        return !ChatObject.isNotInChat(chat) && !chat.min && !ChatObject.isKickedFromChat(chat);
    }
}
