/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_forum;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ghost mode: the client keeps working as usual, but the requests that tell the server what you
 * are doing are dropped or rewritten before they leave the device.
 *
 * <p>Everything is filtered in one place, {@code ConnectionsManager.sendRequestInternal}, so a
 * new call site added by an update cannot leak a read receipt behind our back. Requests that the
 * mode itself has to send (marking a chat read when you reply, going offline) are put into
 * {@link #bypass} first and pass through untouched.
 */
public final class TosGhost {

    private static final Set<TLObject> bypass = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private static final Set<Class<?>> READING = new HashSet<>(Arrays.asList(
            TLRPC.TL_messages_readHistory.class,
            TLRPC.TL_messages_readEncryptedHistory.class,
            TLRPC.TL_messages_readDiscussion.class,
            TLRPC.TL_channels_readHistory.class,
            TLRPC.TL_messages_markDialogUnread.class,
            TLRPC.TL_messages_readMessageContents.class,
            TLRPC.TL_channels_readMessageContents.class
    ));

    private static final Set<Class<?>> TYPING = new HashSet<>(Arrays.asList(
            TLRPC.TL_messages_setTyping.class,
            TLRPC.TL_messages_setEncryptedTyping.class
    ));

    private static final Set<Class<?>> STORIES = new HashSet<>(Arrays.asList(
            TL_stories.TL_stories_readStories.class,
            TL_stories.TL_stories_incrementStoryViews.class
    ));

    /** Requests after which the server considers you online for a while. */
    private static final Set<Class<?>> ONLINE = new HashSet<>();

    static {
        ONLINE.addAll(READING);
        ONLINE.addAll(TYPING);
        ONLINE.addAll(STORIES);
        ONLINE.addAll(Arrays.asList(
                TLRPC.TL_messages_sendMessage.class,
                TLRPC.TL_messages_sendMedia.class,
                TLRPC.TL_messages_sendMultiMedia.class,
                TLRPC.TL_messages_sendInlineBotResult.class,
                TLRPC.TL_messages_sendEncrypted.class,
                TLRPC.TL_messages_sendEncryptedFile.class,
                TLRPC.TL_messages_sendEncryptedMultiMedia.class,
                TLRPC.TL_messages_sendEncryptedService.class,
                TLRPC.TL_messages_sendReaction.class,
                TLRPC.TL_messages_sendVote.class,
                TLRPC.TL_messages_forwardMessages.class,
                TLRPC.TL_messages_editMessage.class,
                TLRPC.TL_messages_createChat.class,
                TLRPC.TL_channels_createChannel.class,
                TLRPC.TL_channels_leaveChannel.class,
                TLRPC.TL_messages_updatePinnedMessage.class,
                TL_forum.TL_messages_createForumTopic.class,
                TL_forum.TL_messages_deleteTopicHistory.class,
                TL_forum.TL_messages_editForumTopic.class,
                TL_stories.TL_stories_sendStory.class
        ));
    }

    private TosGhost() {
    }

    /**
     * Called for every outgoing request, on the stage queue.
     *
     * @return the request to send, or null when it must not be sent at all
     */
    public static TLObject filter(int account, TLObject request) {
        if (request == null) {
            return null;
        }
        if (bypass.remove(request)) {
            return request;
        }
        if (request instanceof TL_account.updateStatus) {
            if (online(account)) {
                ((TL_account.updateStatus) request).offline = true;
            }
            return request;
        }
        final Class<?> type = request.getClass();
        if (READING.contains(type)) {
            if (blocksReading(account, dialogIdOf(request))) {
                return null;
            }
        } else if (TYPING.contains(type)) {
            if (blocksTyping(account, dialogIdOf(request))) {
                return null;
            }
        } else if (STORIES.contains(type)) {
            if (stories(account)) {
                return null;
            }
        }
        return request;
    }

    /** Called right after a request has been handed to the connection. */
    public static void afterSent(int account, TLObject request) {
        if (request == null || !offline(account)) {
            return;
        }
        if (!ONLINE.contains(request.getClass())) {
            return;
        }
        TL_account.updateStatus offline = new TL_account.updateStatus();
        offline.offline = true;
        bypass.add(offline);
        ConnectionsManager.getInstance(account).sendRequest(offline, null);
    }

    /** Called before a message leaves the app, so replying does not look like reading nothing. */
    public static void beforeSend(int account, TLObject request) {
        if (!TosConfig.readOnInteract(account) || request == null) {
            return;
        }
        long dialogId = 0;
        int maxId = 0;
        if (request instanceof TLRPC.TL_messages_sendReaction) {
            TLRPC.TL_messages_sendReaction reaction = (TLRPC.TL_messages_sendReaction) request;
            dialogId = DialogObject.getPeerDialogId(reaction.peer);
            maxId = reaction.msg_id;
        } else if (request instanceof TLRPC.TL_messages_sendVote) {
            TLRPC.TL_messages_sendVote vote = (TLRPC.TL_messages_sendVote) request;
            dialogId = DialogObject.getPeerDialogId(vote.peer);
            maxId = vote.msg_id;
        } else if (request instanceof TLRPC.TL_messages_sendMessage) {
            dialogId = DialogObject.getPeerDialogId(((TLRPC.TL_messages_sendMessage) request).peer);
        } else if (request instanceof TLRPC.TL_messages_sendMedia) {
            dialogId = DialogObject.getPeerDialogId(((TLRPC.TL_messages_sendMedia) request).peer);
        } else if (request instanceof TLRPC.TL_messages_forwardMessages) {
            dialogId = DialogObject.getPeerDialogId(((TLRPC.TL_messages_forwardMessages) request).to_peer);
        }
        markRead(account, dialogId, maxId);
    }

    private static void markRead(int account, long dialogId, int maxId) {
        if (dialogId == 0) {
            return;
        }
        TLRPC.InputPeer peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        if (peer == null) {
            return;
        }
        TLObject request;
        if (peer.channel_id != 0) {
            TLRPC.TL_channels_readHistory history = new TLRPC.TL_channels_readHistory();
            history.channel = MessagesController.getInputChannel(peer);
            history.max_id = maxId;
            request = history;
        } else {
            TLRPC.TL_messages_readHistory history = new TLRPC.TL_messages_readHistory();
            history.peer = peer;
            history.max_id = maxId;
            request = history;
        }
        bypass.add(request);
        ConnectionsManager.getInstance(account).sendRequest(request, null);
    }

    public static boolean blocksReading(int account, Long dialogId) {
        return reading(account);
    }

    public static boolean blocksTyping(int account, Long dialogId) {
        return typing(account);
    }

    // The five options are only applied while the master switch is on, so a leftover option
    // cannot keep hiding something after the user turned ghost mode off.

    private static boolean online(int account) {
        return TosConfig.ghostEnabled(account) && TosConfig.ghostHideOnline(account);
    }

    private static boolean offline(int account) {
        return TosConfig.ghostEnabled(account) && TosConfig.ghostImmediateOffline(account);
    }

    private static boolean typing(int account) {
        return TosConfig.ghostEnabled(account) && TosConfig.ghostHideTyping(account);
    }

    private static boolean reading(int account) {
        return TosConfig.ghostEnabled(account) && TosConfig.ghostHideReading(account);
    }

    private static boolean stories(int account) {
        return TosConfig.ghostEnabled(account) && TosConfig.ghostNoReadStories(account);
    }

    private static Long dialogIdOf(TLObject request) {
        long dialogId = 0;
        if (request instanceof TLRPC.TL_messages_readHistory) {
            TLRPC.InputPeer peer = ((TLRPC.TL_messages_readHistory) request).peer;
            if (peer != null) {
                dialogId = DialogObject.getPeerDialogId(peer);
            }
        } else if (request instanceof TLRPC.TL_messages_readDiscussion) {
            TLRPC.InputPeer peer = ((TLRPC.TL_messages_readDiscussion) request).peer;
            if (peer != null) {
                dialogId = DialogObject.getPeerDialogId(peer);
            }
        } else if (request instanceof TLRPC.TL_channels_readHistory) {
            TLRPC.InputChannel channel = ((TLRPC.TL_channels_readHistory) request).channel;
            if (channel != null) {
                dialogId = -channel.channel_id;
            }
        } else if (request instanceof TLRPC.TL_channels_readMessageContents) {
            TLRPC.InputChannel channel = ((TLRPC.TL_channels_readMessageContents) request).channel;
            if (channel != null) {
                dialogId = -channel.channel_id;
            }
        } else if (request instanceof TLRPC.TL_messages_readEncryptedHistory) {
            if (((TLRPC.TL_messages_readEncryptedHistory) request).peer != null) {
                dialogId = DialogObject.makeEncryptedDialogId(((TLRPC.TL_messages_readEncryptedHistory) request).peer.chat_id);
            }
        } else if (request instanceof TLRPC.TL_messages_markDialogUnread) {
            TLRPC.InputDialogPeer dialogPeer = ((TLRPC.TL_messages_markDialogUnread) request).peer;
            if (dialogPeer instanceof TLRPC.TL_inputDialogPeer && ((TLRPC.TL_inputDialogPeer) dialogPeer).peer != null) {
                dialogId = DialogObject.getPeerDialogId(((TLRPC.TL_inputDialogPeer) dialogPeer).peer);
            }
        } else if (request instanceof TLRPC.TL_messages_setTyping) {
            TLRPC.InputPeer peer = ((TLRPC.TL_messages_setTyping) request).peer;
            if (peer != null) {
                dialogId = DialogObject.getPeerDialogId(peer);
            }
        } else if (request instanceof TLRPC.TL_messages_setEncryptedTyping) {
            TLRPC.TL_inputEncryptedChat chat = ((TLRPC.TL_messages_setEncryptedTyping) request).peer;
            if (chat != null) {
                dialogId = DialogObject.makeEncryptedDialogId(chat.chat_id);
            }
        }
        if (dialogId == 0) {
            dialogId = openedChatId();
        }
        return dialogId == 0 ? null : dialogId;
    }

    private static long openedChatId() {
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment instanceof org.telegram.ui.ChatActivity) {
            return ((org.telegram.ui.ChatActivity) fragment).getDialogId();
        }
        return 0;
    }

    /** Flips the master switch and tells the user what happened. */
    public static void toggle(int account, BaseFragment fragment) {
        boolean enabled = !TosConfig.ghostEnabled(account);
        TosConfig.setGhostEnabled(account, enabled);
        if (fragment != null) {
            BulletinFactory.of(fragment)
                    .createSuccessBulletin(LocaleController.getString(enabled ? R.string.TosGhostEnabled : R.string.TosGhostDisabled))
                    .show();
        }
    }
}
