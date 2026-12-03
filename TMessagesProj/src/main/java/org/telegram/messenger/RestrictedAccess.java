package org.telegram.messenger;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_bots;
import org.telegram.tgnet.tl.TL_chatlists;
import org.telegram.tgnet.tl.TL_communities;
import org.telegram.tgnet.tl.TL_ephemeral;
import org.telegram.tgnet.tl.TL_phone;
import org.telegram.tgnet.tl.TL_stars;
import org.telegram.tgnet.tl.TL_stories;

/** Conversation access based on the account's synchronized Telegram contacts and chats. */
public final class RestrictedAccess {
    public static final boolean CONTACT_ADD_ENABLED = false;
    public static final boolean CONTACT_DELETE_ENABLED = false;
    public static final boolean CHAT_JOIN_ENABLED = false;
    public static final boolean CHAT_LEAVE_ENABLED = false;
    public static final boolean CHAT_CREATION_ENABLED = false;
    public static final boolean INVITE_PRIVACY_EDITING_ENABLED = false;
    public static final boolean PHONEBOOK_SYNC_ENABLED = false;
    public static final boolean BOTS_ENABLED = false;
    public static final boolean CONFERENCE_CALLS_ENABLED = false;
    public static final boolean ACCOUNT_SWITCHING_ENABLED = false;
    public static final boolean SESSION_AUTHORIZATION_ENABLED = false;

    private RestrictedAccess() {
    }

    public static boolean canAccess(int account, long dialogId) {
        if (!UserConfig.isValidAccount(account) || (!ACCOUNT_SWITCHING_ENABLED && account != UserConfig.selectedAccount)
                || dialogId == 0 || UserObject.isService(dialogId) || dialogId == UserObject.VERIFY) {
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

    public static boolean canAuthenticate(int account) {
        return account == UserConfig.selectedAccount && !UserConfig.getInstance(account).isClientActivated();
    }

    private static boolean changesAccess(int account, TLObject request) {
        if (request instanceof TL_account.setPrivacy) {
            return ((TL_account.setPrivacy) request).key instanceof TLRPC.TL_inputPrivacyKeyChatInvite;
        }
        if (request instanceof TLRPC.TL_contacts_addContact) {
            TLRPC.InputUser user = ((TLRPC.TL_contacts_addContact) request).id;
            return user == null || !ContactsController.getInstance(account).isContact(user.user_id);
        }
        if (request instanceof TLRPC.TL_messages_addChatUser) {
            TLRPC.TL_messages_addChatUser invite = (TLRPC.TL_messages_addChatUser) request;
            return !canAccess(account, -invite.chat_id) || !canInviteUser(account, invite.user_id);
        }
        if (request instanceof TLRPC.TL_channels_inviteToChannel) {
            TLRPC.TL_channels_inviteToChannel invite = (TLRPC.TL_channels_inviteToChannel) request;
            if (invite.channel == null || !canAccess(account, -invite.channel.channel_id)) {
                return true;
            }
            for (TLRPC.InputUser user : invite.users) {
                if (!canInviteUser(account, user)) {
                    return true;
                }
            }
            return false;
        }
        if (request instanceof TLRPC.TL_payments_getPaymentForm) {
            return ((TLRPC.TL_payments_getPaymentForm) request).invoice instanceof TLRPC.TL_inputInvoiceChatInviteSubscription;
        }
        if (request instanceof TLRPC.TL_payments_sendPaymentForm) {
            return ((TLRPC.TL_payments_sendPaymentForm) request).invoice instanceof TLRPC.TL_inputInvoiceChatInviteSubscription;
        }
        if (request instanceof TL_stars.TL_payments_sendStarsForm) {
            return ((TL_stars.TL_payments_sendStarsForm) request).invoice instanceof TLRPC.TL_inputInvoiceChatInviteSubscription;
        }
        if (request instanceof TL_stars.TL_fulfillStarsSubscription) {
            return !canAccessInputPeer(account, ((TL_stars.TL_fulfillStarsSubscription) request).peer);
        }
        if (!CHAT_LEAVE_ENABLED && request instanceof TLRPC.TL_messages_deleteChatUser) {
            TLRPC.InputUser user = ((TLRPC.TL_messages_deleteChatUser) request).user_id;
            return user == null || user instanceof TLRPC.TL_inputUserSelf
                    || user.user_id == UserConfig.getInstance(account).getClientUserId();
        }
        return !CONTACT_DELETE_ENABLED && (request instanceof TLRPC.TL_contacts_deleteContacts
                    || request instanceof TLRPC.TL_contacts_deleteByPhones)
                || !CHAT_LEAVE_ENABLED && (request instanceof TLRPC.TL_channels_leaveChannel
                    || request instanceof TL_chatlists.TL_chatlists_leaveChatlist
                    || request instanceof TLRPC.TL_channels_deleteChannel
                    || request instanceof TLRPC.TL_messages_deleteChat)
                || request instanceof TLRPC.TL_contacts_importContacts
                || request instanceof TLRPC.TL_contacts_importContactToken
                || request instanceof TLRPC.TL_contacts_importCard
                || request instanceof TLRPC.TL_contacts_acceptContact
                || request instanceof TLRPC.TL_contacts_resetSaved
                || request instanceof TLRPC.TL_messages_importChatInvite
                || request instanceof TLRPC.TL_channels_joinChannel
                || request instanceof TL_chatlists.TL_chatlists_joinChatlistInvite
                || request instanceof TL_chatlists.TL_chatlists_joinChatlistUpdates
                || request instanceof TLRPC.TL_messages_createChat
                || request instanceof TLRPC.TL_channels_createChannel
                || request instanceof TL_communities.TL_communities_create
                || request instanceof TLRPC.TL_messages_migrateChat
                || request instanceof TL_bots.createBot;
    }

    private static boolean canInviteUser(int account, TLRPC.InputUser user) {
        if (user == null || user instanceof TLRPC.TL_inputUserSelf
                || user.user_id == UserConfig.getInstance(account).getClientUserId()) {
            return false;
        }
        return canAccessInputUser(account, user);
    }

    private static boolean authorizesSession(TLObject request) {
        return request instanceof TLRPC.TL_auth_acceptLoginToken
                || request instanceof TLRPC.TL_auth_exportLoginToken
                || request instanceof TLRPC.TL_auth_importLoginToken
                || request instanceof TLRPC.TL_messages_requestUrlAuth
                || request instanceof TLRPC.TL_messages_acceptUrlAuth
                || request instanceof TL_account.getAuthorizationForm
                || request instanceof TL_account.acceptAuthorization
                || request instanceof TL_account.initPasskeyRegistration
                || request instanceof TL_account.registerPasskey
                || request instanceof TL_account.deletePasskey
                || request instanceof TL_account.resetAuthorization
                || request instanceof TLRPC.TL_auth_resetAuthorizations
                || request instanceof TL_account.sendChangePhoneCode
                || request instanceof TL_account.changePhone
                || request instanceof TL_account.updatePasswordSettings
                || request instanceof TL_account.resetPassword
                || request instanceof TL_account.deleteAccount
                || request instanceof TL_account.changeAuthorizationSettings
                    && ((TL_account.changeAuthorizationSettings) request).confirmed;
    }

    private static boolean interactsWithBot(TLObject request) {
        return request instanceof TLRPC.TL_messages_startBot
                || request instanceof TLRPC.TL_messages_getInlineBotResults
                || request instanceof TLRPC.TL_messages_sendInlineBotResult
                || request instanceof TLRPC.TL_messages_getBotCallbackAnswer
                || request instanceof TLRPC.TL_messages_getBotWidgetQueryAnswer
                || request instanceof TLRPC.TL_messages_sendBotRequestedPeer
                || request instanceof TLRPC.TL_messages_inviteUsersToBot
                || request instanceof TLRPC.TL_messages_getAttachMenuBots
                || request instanceof TLRPC.TL_messages_getAttachMenuBot
                || request instanceof TLRPC.TL_messages_toggleBotInAttachMenu
                || request instanceof TLRPC.TL_messages_getBotApp
                || request instanceof TLRPC.TL_messages_requestWebView
                || request instanceof TLRPC.TL_messages_requestMainWebView
                || request instanceof TLRPC.TL_messages_requestAppWebView
                || request instanceof TLRPC.TL_messages_requestSimpleWebView
                || request instanceof TLRPC.TL_messages_requestChatJoinWebView
                || request instanceof TLRPC.TL_messages_prolongWebView
                || request instanceof TLRPC.TL_messages_sendWebViewData
                || request instanceof TLRPC.TL_messages_getWebViewResult
                || request instanceof TL_bots.getRequestedWebViewButton
                || request instanceof TL_bots.invokeWebViewCustomMethod
                || request instanceof TL_account.updateConnectedBot
                || request instanceof TL_account.confirmBotConnection;
    }

    // Recheck at dispatch for delayed uploads, retries, and callers outside SendMessagesHelper.
    public static boolean canDispatch(int account, TLObject request) {
        if (changesAccess(account, request)
                || !SESSION_AUTHORIZATION_ENABLED && authorizesSession(request)
                || !BOTS_ENABLED && interactsWithBot(request)) {
            return false;
        }
        if (request instanceof TLRPC.TL_auth_sendCode
                || request instanceof TLRPC.TL_auth_signIn
                || request instanceof TLRPC.TL_auth_signUp
                || request instanceof TLRPC.TL_auth_checkPassword
                || request instanceof TLRPC.TL_auth_resendCode
                || request instanceof TLRPC.TL_auth_resetLoginEmail
                || request instanceof TLRPC.TL_auth_requestFirebaseSms
                || request instanceof TLRPC.TL_auth_requestPasswordRecovery
                || request instanceof TLRPC.TL_auth_checkRecoveryPassword
                || request instanceof TLRPC.TL_auth_recoverPassword
                || request instanceof TL_account.initPasskeyLogin
                || request instanceof TL_account.finishPasskeyLogin) {
            return canAuthenticate(account);
        }
        if (request instanceof TLRPC.TL_messages_sendMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendMessage) request).peer);
        } else if (request instanceof TL_ephemeral.TL_sendMessage) {
            return canAccessInputPeer(account, ((TL_ephemeral.TL_sendMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendMedia) {
            TLRPC.TL_messages_sendMedia sendMedia = (TLRPC.TL_messages_sendMedia) request;
            return !(sendMedia.media instanceof TLRPC.TL_inputMediaGame) && canAccessInputPeer(account, sendMedia.peer);
        } else if (request instanceof TLRPC.TL_messages_sendMultiMedia) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendMultiMedia) request).peer);
        } else if (request instanceof TLRPC.TL_messages_forwardMessages) {
            TLRPC.TL_messages_forwardMessages forward = (TLRPC.TL_messages_forwardMessages) request;
            // Upstream uses an empty source peer for non-channel message IDs.
            return canAccessInputPeer(account, forward.to_peer)
                    && (forward.from_peer instanceof TLRPC.TL_inputPeerEmpty || canAccessInputPeer(account, forward.from_peer));
        } else if (request instanceof TLRPC.TL_messages_forwardMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_forwardMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendScheduledMessages) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendScheduledMessages) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendQuickReplyMessages) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendQuickReplyMessages) request).peer);
        } else if (request instanceof TLRPC.TL_messages_editMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_editMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendVote) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendVote) request).peer);
        } else if (request instanceof TLRPC.TL_messages_getDiscussionMessage) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_getDiscussionMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_getReplies) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_getReplies) request).peer);
        } else if (request instanceof TL_stories.TL_stories_getPeerStories) {
            return canAccessInputPeer(account, ((TL_stories.TL_stories_getPeerStories) request).peer);
        } else if (request instanceof TL_stories.TL_stories_getStoriesByID) {
            return canAccessInputPeer(account, ((TL_stories.TL_stories_getStoriesByID) request).peer);
        } else if (request instanceof TL_stories.TL_stories_getPinnedStories) {
            return canAccessInputPeer(account, ((TL_stories.TL_stories_getPinnedStories) request).peer);
        } else if (request instanceof TL_stories.TL_getAlbums) {
            return canAccessInputPeer(account, ((TL_stories.TL_getAlbums) request).peer);
        } else if (request instanceof TL_stories.TL_stories_sendStory) {
            return canAccessInputPeer(account, ((TL_stories.TL_stories_sendStory) request).peer);
        } else if (request instanceof TL_stories.TL_stories_sendReaction) {
            return canAccessInputPeer(account, ((TL_stories.TL_stories_sendReaction) request).peer);
        } else if (request instanceof TLRPC.TL_messages_addPollAnswer) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_addPollAnswer) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendReaction) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendReaction) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendPaidReaction) {
            return canAccessInputPeer(account, ((TLRPC.TL_messages_sendPaidReaction) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendEncrypted) {
            return canSendEncrypted(account, ((TLRPC.TL_messages_sendEncrypted) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendEncryptedFile) {
            return canSendEncrypted(account, ((TLRPC.TL_messages_sendEncryptedFile) request).peer);
        } else if (request instanceof TL_phone.getGroupCall) {
            TLRPC.InputGroupCall call = ((TL_phone.getGroupCall) request).call;
            return CONFERENCE_CALLS_ENABLED
                    || !(call instanceof TLRPC.TL_inputGroupCallSlug || call instanceof TLRPC.TL_inputGroupCallInviteMessage);
        } else if (request instanceof TL_phone.createConferenceCall) {
            return CONFERENCE_CALLS_ENABLED;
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
        return isEligibleContact(user) && ContactsController.getInstance(account).isContact(user.id);
    }

    static boolean isEligibleContact(TLRPC.User user) {
        return !UserObject.isDeleted(user) && !user.min && !user.bot && UserObject.isContact(user);
    }

    public static boolean isMember(TLRPC.Chat chat) {
        return !ChatObject.isNotInChat(chat) && !chat.min && !ChatObject.isKickedFromChat(chat);
    }
}
