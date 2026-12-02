package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.TextUtils.TruncateAt;
import android.text.style.URLSpan;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.exteragram.messenger.ExteraConfig;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.Bulletin.UsersLayout;
import org.telegram.ui.Components.Forum.ForumUtilities;
import org.telegram.ui.Components.Reactions.ReactionsEffectOverlay;
import org.telegram.ui.Components.Reactions.ReactionsLayoutInBubble;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProviderThemed;
import org.telegram.ui.Components.chat.ViewPositionWatcher;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Native replacement for the "In-App Notifications" plugin.
 * Shows Telegram-style bulletins for the chats picked in the notification sources screen.
 */
public class InAppNotificationsController {

    public static final int ACTION_READ = 0;
    public static final int ACTION_REACTION = 1;
    public static final int ACTION_REPLY = 2;

    public static final int MODE_ALL = 0;
    public static final int MODE_REPLIES = 1;
    public static final int MODE_MENTIONS = 2;
    public static final int MODE_REPLIES_MENTIONS = 3;

    private static final String SOUND_FILE_NAME = "in_app_notifications_sound";
    private static final long RECENT_TTL_MS = 2000;

    private static final SparseArray<InAppNotificationsController> instances = new SparseArray<>();

    public static InAppNotificationsController getInstance(int account) {
        InAppNotificationsController controller = instances.get(account);
        if (controller == null) {
            controller = new InAppNotificationsController(account);
            instances.put(account, controller);
        }
        return controller;
    }

    public static InAppNotificationsController getInstance() {
        return getInstance(UserConfig.selectedAccount);
    }

    public static File getCustomSoundFile() {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), SOUND_FILE_NAME);
    }

    public static class Source {
        public long dialogId;
        public long topicId;
        public String title;
        public String kind;
        public int mode;

        public Source() {
        }

        public Source(long dialogId, long topicId, String title, String kind, int mode) {
            this.dialogId = dialogId;
            this.topicId = topicId;
            this.title = title;
            this.kind = kind;
            this.mode = mode;
        }

        public String key() {
            return dialogId + ":" + topicId;
        }
    }

    private final int currentAccount;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final HashMap<String, Long> recentMessages = new HashMap<>();
    private FrameLayout overlay;
    private View overlayHost;

    private Ringtone activeRingtone;
    private MediaPlayer activePlayer;
    private int soundToken;

    private Bulletin currentBulletin;

    private final Bulletin.Delegate delegate = new Bulletin.Delegate() {
        @Override
        public int getBottomOffset(int tag) {
            return 0;
        }

        @Override
        public boolean bottomOffsetAnimated() {
            return true;
        }

        @Override
        public boolean allowLayoutChanges() {
            return true;
        }

        @Override
        public boolean clipWithGradient(int tag) {
            return false;
        }

        @Override
        public void onBottomOffsetChange(float offset) {
        }

        @Override
        public void onShow(Bulletin bulletin) {
        }

        @Override
        public void onHide(Bulletin bulletin) {
        }
    };

    private InAppNotificationsController(int account) {
        currentAccount = account;
    }

    //region sources

    public ArrayList<Source> loadSources() {
        ArrayList<Source> sources = new ArrayList<>();
        String raw = ExteraConfig.getInAppNotificationSources();
        if (TextUtils.isEmpty(raw)) {
            return sources;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                long dialogId = object.optLong("dialog_id", 0);
                if (dialogId == 0) {
                    continue;
                }
                Source source = new Source();
                source.dialogId = dialogId;
                source.topicId = object.optLong("topic_id", 0);
                source.title = object.optString("title", String.valueOf(dialogId));
                source.kind = object.optString("kind", "group");
                source.mode = object.optInt("mode", MODE_ALL);
                if (source.mode < MODE_ALL || source.mode > MODE_REPLIES_MENTIONS) {
                    source.mode = MODE_ALL;
                }
                sources.add(source);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return sources;
    }

    public void saveSources(List<Source> sources) {
        try {
            JSONArray array = new JSONArray();
            for (Source source : sources) {
                JSONObject object = new JSONObject();
                object.put("dialog_id", source.dialogId);
                object.put("topic_id", source.topicId);
                object.put("title", source.title);
                object.put("kind", source.kind);
                object.put("mode", source.mode);
                array.put(object);
            }
            ExteraConfig.setInAppNotificationSources(array.toString());
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public boolean addSource(long dialogId, long topicId) {
        ArrayList<Source> sources = loadSources();
        for (Source source : sources) {
            if (source.dialogId == dialogId && source.topicId == topicId) {
                return false;
            }
        }
        sources.add(resolveSource(dialogId, topicId));
        saveSources(sources);
        return true;
    }

    public void removeSource(long dialogId, long topicId) {
        ArrayList<Source> sources = loadSources();
        for (int i = sources.size() - 1; i >= 0; i--) {
            Source source = sources.get(i);
            if (source.dialogId == dialogId && source.topicId == topicId) {
                sources.remove(i);
            }
        }
        saveSources(sources);
    }

    public Source resolveSource(long dialogId, long topicId) {
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        String title;
        String kind;
        if (dialogId > 0) {
            TLRPC.User user = messagesController.getUser(dialogId);
            title = user != null ? UserObject.getUserName(user) : String.valueOf(dialogId);
            if (TextUtils.isEmpty(title)) {
                title = String.valueOf(dialogId);
            }
            kind = "user";
            topicId = 0;
        } else {
            TLRPC.Chat chat = messagesController.getChat(-dialogId);
            if (chat == null) {
                title = String.valueOf(dialogId);
                kind = "group";
            } else {
                title = !TextUtils.isEmpty(chat.title) ? chat.title : String.valueOf(dialogId);
                if (ChatObject.isForum(chat)) {
                    kind = "forum";
                } else if (ChatObject.isChannelAndNotMegaGroup(chat)) {
                    kind = "channel";
                } else {
                    kind = "group";
                }
            }
            if (topicId != 0) {
                kind = "topic";
                TLRPC.TL_forumTopic topic = messagesController.getTopicsController().findTopic(-dialogId, topicId);
                if (topic != null && !TextUtils.isEmpty(topic.title)) {
                    title = title + " / " + topic.title;
                } else {
                    title = title + " / #" + topicId;
                }
            }
        }
        return new Source(dialogId, topicId, title, kind, MODE_ALL);
    }

    private boolean isSourceAllowed(long dialogId, long topicId, MessageObject message, List<Source> sources) {
        for (Source source : sources) {
            if (source.dialogId != dialogId) {
                continue;
            }
            if (source.topicId != 0 && source.topicId != topicId) {
                continue;
            }
            if (isSourceModeAllowed(source, message)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSourceModeAllowed(Source source, MessageObject message) {
        if (source.mode == MODE_ALL || message == null) {
            return true;
        }
        if (source.mode == MODE_REPLIES || source.mode == MODE_REPLIES_MENTIONS) {
            if (isReplyToMe(message)) {
                return true;
            }
        }
        if (source.mode == MODE_MENTIONS || source.mode == MODE_REPLIES_MENTIONS) {
            TLRPC.User currentUser = UserConfig.getInstance(currentAccount).getCurrentUser();
            if (isMentionForMe(message, currentUser)) {
                return true;
            }
        }
        return false;
    }

    private boolean isReplyToMe(MessageObject message) {
        try {
            TLRPC.Message owner = message.messageOwner;
            if (owner == null || owner.reply_to == null) {
                return false;
            }
            int replyId = owner.reply_to.reply_to_msg_id;
            if (replyId == 0) {
                return false;
            }
            if (message.replyMessageObject != null) {
                return message.replyMessageObject.isOut();
            }
            TLRPC.Message reply = MessagesStorage.getInstance(currentAccount).getMessage(message.getDialogId(), replyId);
            return reply != null && reply.out;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isMentionForMe(MessageObject message, TLRPC.User currentUser) {
        try {
            TLRPC.Message owner = message.messageOwner;
            if (owner == null) {
                return false;
            }
            if (owner.mentioned) {
                return true;
            }
            String username = currentUser != null ? currentUser.username : null;
            if (!TextUtils.isEmpty(username)) {
                String needle = "@" + username.toLowerCase();
                if (owner.message != null && owner.message.toLowerCase().contains(needle)) {
                    return true;
                }
            }
            if (owner.entities != null && currentUser != null) {
                for (TLRPC.MessageEntity entity : owner.entities) {
                    if (entity instanceof TLRPC.TL_messageEntityMentionName
                            && ((TLRPC.TL_messageEntityMentionName) entity).user_id == currentUser.id) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return false;
    }

    //endregion

    //region notifications

    public void onNewMessages(long dialogId, ArrayList<MessageObject> messages, int mode) {
        if (!ExteraConfig.getInAppNotifications()) {
            return;
        }
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post(() -> onNewMessages(dialogId, messages, mode));
            return;
        }
        if (messages == null || messages.isEmpty()) {
            return;
        }
        if (mode != org.telegram.ui.ChatActivity.MODE_DEFAULT) {
            return;
        }
        if (!LaunchActivity.isResumed || ApplicationLoader.mainInterfacePaused) {
            return;
        }
        if (ExteraConfig.getInAppNotificationCurrentAccountOnly()
                && UserConfig.getActivatedAccountsCount() > 1
                && currentAccount != UserConfig.selectedAccount) {
            return;
        }
        BaseFragment lastFragment = LaunchActivity.getLastFragment();
        if (lastFragment == null || lastFragment.getParentActivity() == null) {
            return;
        }
        ArrayList<Source> sources = loadSources();
        if (sources.isEmpty()) {
            return;
        }

        MessageObject target = null;
        for (int i = messages.size() - 1; i >= 0; i--) {
            MessageObject message = messages.get(i);
            if (message == null || message.getId() <= 0 || message.isOut() || message.isSending()
                    || message.messageOwner == null || message.messageOwner.action != null) {
                continue;
            }
            if (isSourceAllowed(dialogId, message.getTopicId(), message, sources)) {
                target = message;
                break;
            }
        }
        if (target == null || isDuplicate(target)) {
            return;
        }
        if (lastFragment instanceof org.telegram.ui.ChatActivity) {
            org.telegram.ui.ChatActivity chatActivity = (org.telegram.ui.ChatActivity) lastFragment;
            long openTopicId = chatActivity.getTopicId();
            if (chatActivity.getDialogId() == dialogId
                    && (openTopicId == 0 || openTopicId == target.getTopicId())) {
                return;
            }
        }

        TLRPC.User currentUser = UserConfig.getInstance(currentAccount).getCurrentUser();
        long fromId = target.getFromChatId();
        if (currentUser != null && fromId != 0 && fromId == currentUser.id) {
            return;
        }

        TLRPC.Chat chat = dialogId < 0 ? MessagesController.getInstance(currentAccount).getChat(-dialogId) : null;
        if (chat != null && (chat.kicked || chat.left || chat.deactivated)) {
            return;
        }

        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        boolean showTopics = ExteraConfig.getInAppNotificationShowTopics();
        String title = "";
        if (UserConfig.getActivatedAccountsCount() > 1 && !ExteraConfig.getInAppNotificationCurrentAccountOnly() && currentUser != null) {
            title += UserObject.getUserName(currentUser) + " \u2192 ";
        }

        if (dialogId < 0) {
            if (chat == null) {
                return;
            }
            String senderName;
            String topicTitle = null;
            if (target.isFromChat() || ChatObject.isChannel(chat)) {
                senderName = getSenderName(fromId, chat);
                title += chat.title;
                if (ChatObject.isForum(chat) && showTopics) {
                    TLRPC.TL_forumTopic topic = messagesController.getTopicsController().findTopic(-dialogId, target.getTopicId());
                    if (topic != null) {
                        topicTitle = topic.title;
                    }
                }
            } else {
                senderName = getSenderName(fromId, chat);
                title += chat.title;
            }
            showBulletin(chat, title, target, senderName, topicTitle, false);
        } else {
            TLRPC.User user = messagesController.getUser(dialogId);
            if (user == null) {
                return;
            }
            String topicTitle = null;
            if (user.bot && user.bot_forum_view && showTopics) {
                TLRPC.TL_forumTopic topic = messagesController.getTopicsController().findTopic(dialogId, target.getTopicId());
                if (topic != null) {
                    topicTitle = topic.title;
                }
            }
            String userName = UserObject.getUserName(user);
            title += !TextUtils.isEmpty(userName) ? userName : LocaleController.getString(R.string.InAppNotificationNewMessage);
            showBulletin(user, title, target, "", topicTitle, false);
        }

        vibrate();
        playSound(getDuration());
    }

    private String getSenderName(long fromId, TLRPC.Chat chat) {
        if (fromId == 0) {
            return "";
        }
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        if (fromId > 0) {
            TLRPC.User user = messagesController.getUser(fromId);
            if (user != null) {
                return UserObject.getUserName(user);
            }
        } else {
            TLRPC.Chat fromChat = messagesController.getChat(-fromId);
            if (fromChat != null) {
                return fromChat.title;
            }
        }
        return "";
    }

    private boolean isDuplicate(MessageObject message) {
        long now = System.currentTimeMillis();
        java.util.Iterator<java.util.Map.Entry<String, Long>> iterator = recentMessages.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().getValue() > RECENT_TTL_MS) {
                iterator.remove();
            }
        }
        String key = currentAccount + ":" + message.getDialogId() + ":" + message.getId();
        if (recentMessages.containsKey(key)) {
            return true;
        }
        recentMessages.put(key, now);
        return false;
    }

    public int getSoundPreviewDuration() {
        return getDuration();
    }

    private int getDuration() {
        int type = ExteraConfig.getInAppNotificationDuration();
        switch (type) {
            case 1:
                return 2750;
            case 2:
                return 5000;
            case 3:
                int custom = Math.max(1, Math.min(60, ExteraConfig.getInAppNotificationDurationCustom()));
                return custom * 1000;
            default:
                return 1500;
        }
    }

    public void previewVibration() {
        vibrate();
    }

    @SuppressWarnings("deprecation")
    private void vibrate() {
        if (!ExteraConfig.getInAppNotificationVibrate()) {
            return;
        }
        try {
            Vibrator vibrator = (Vibrator) ApplicationLoader.applicationContext.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            int power = ExteraConfig.getInAppNotificationVibratePower();
            long duration = power == 1 ? 200 : power == 2 ? 300 : 100;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                int amplitude = power == 1 ? 160 : power == 2 ? 255 : 80;
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude));
            } else {
                vibrator.vibrate(duration);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public void stopSound() {
        soundToken++;
        if (activeRingtone != null) {
            try {
                activeRingtone.stop();
            } catch (Exception ignore) {
            }
            activeRingtone = null;
        }
        if (activePlayer != null) {
            try {
                activePlayer.stop();
            } catch (Exception ignore) {
            }
            try {
                activePlayer.release();
            } catch (Exception ignore) {
            }
            activePlayer = null;
        }
    }

    public void playSound(int durationMs) {
        if (!ExteraConfig.getInAppNotificationSound()) {
            return;
        }
        stopSound();
        int token = soundToken;
        int source = ExteraConfig.getInAppNotificationSoundSource();
        Context context = ApplicationLoader.applicationContext;
        try {
            if (source == 0) {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                Ringtone ringtone = RingtoneManager.getRingtone(context, uri);
                if (ringtone != null) {
                    activeRingtone = ringtone;
                    ringtone.play();
                }
            } else if (source == 1) {
                MediaPlayer player = MediaPlayer.create(context, R.raw.sound_in);
                if (player != null) {
                    activePlayer = player;
                    player.setOnCompletionListener(mp -> {
                        if (activePlayer == mp) {
                            activePlayer = null;
                        }
                        mp.release();
                    });
                    player.start();
                }
            } else {
                File file = getCustomSoundFile();
                if (!file.exists()) {
                    return;
                }
                MediaPlayer player = new MediaPlayer();
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                player.setDataSource(file.getAbsolutePath());
                player.setOnPreparedListener(MediaPlayer::start);
                player.setOnCompletionListener(mp -> {
                    if (activePlayer == mp) {
                        activePlayer = null;
                    }
                    mp.release();
                });
                player.prepareAsync();
                activePlayer = player;
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (durationMs > 0) {
            handler.postDelayed(() -> {
                if (token == soundToken) {
                    stopSound();
                }
            }, durationMs);
        }
    }

    //endregion

    //region bulletin

    public void showTestBulletin() {
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null) {
            return;
        }
        TLRPC.User currentUser = UserConfig.getInstance(currentAccount).getCurrentUser();
        if (currentUser == null) {
            return;
        }
        showBulletin(currentUser, UserObject.getUserName(currentUser), null,
                LocaleController.getString(R.string.InAppNotificationTestText), null,
                0, 0, 0, "", null, true);
        vibrate();
        playSound(getDuration());
    }

    private void showBulletin(TLObject avatarObject, String title, @Nullable MessageObject message,
                              String senderName, @Nullable String topicName, boolean testMode) {
        CharSequence text;
        ArrayList<TLRPC.MessageEntity> entities;
        if (message != null) {
            text = message.messageText;
            entities = message.getEntities();
        } else {
            text = senderName;
            entities = null;
        }
        showBulletin(avatarObject, title, message, text, entities, 0, 0, 0, senderName, topicName, testMode);
    }

    private void showBulletin(TLObject avatarObject, String title, @Nullable MessageObject message,
                              @Nullable CharSequence rawText, @Nullable ArrayList<TLRPC.MessageEntity> entities,
                              long dialogId, int messageId, long topicId,
                              String senderName, @Nullable String topicName, boolean testMode) {
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        Context context = fragment.getContext();
        if (context == null) {
            return;
        }
        Theme.ResourcesProvider resourcesProvider = fragment.getResourceProvider();

        final int maxLines = Math.max(1, Math.min(10, ExteraConfig.getInAppNotificationLines()));
        final boolean top = ExteraConfig.getInAppNotificationTop();
        final boolean showTopics = ExteraConfig.getInAppNotificationShowTopics();

        String formattedSender = !TextUtils.isEmpty(senderName) && !TextUtils.equals(senderName, title) ? senderName + ": " : "";
        int lines = maxLines;
        if (showTopics && !TextUtils.isEmpty(topicName)) {
            formattedSender = "#" + topicName + "\n" + formattedSender;
            lines++;
        }
        final String prefix = formattedSender;

        UsersLayout layout = new UsersLayout(context, true, resourcesProvider);
        layout.avatarsImageView.setCount(1);
        layout.avatarsImageView.setObject(0, currentAccount, avatarObject);
        layout.avatarsImageView.setTranslationX(dp(4));
        layout.avatarsImageView.setScaleX(1.2f);
        layout.avatarsImageView.setScaleY(1.2f);
        layout.avatarsImageView.commitTransition(false);

        boolean isChatAvatar = avatarObject instanceof TLRPC.Chat;
        if (isChatAvatar && LocaleController.isRTL) {
            layout.avatarsImageView.setTranslationX(dp(32));
        }
        if (layout.linearLayout.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            int margin = dp(12 + 56 + (isChatAvatar ? 6 : 2) - 24);
            if (!isChatAvatar) {
                margin += dp(4);
            }
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) layout.linearLayout.getLayoutParams();
            if (LocaleController.isRTL) {
                params.rightMargin = margin;
            } else {
                params.leftMargin = margin;
            }
        }

        final int shift = prefix.length();
        CharSequence subtitle;
        if (rawText != null) {
            SpannableStringBuilder builder = new SpannableStringBuilder();
            // Use the plain text here: the entities below are shifted by the prefix length and
            // applied on top, so copying the already styled Spannable would double the spans.
            builder.append(prefix).append(rawText.toString());
            if (entities != null && !entities.isEmpty()) {
                try {
                    for (TLRPC.MessageEntity entity : entities) {
                        entity.offset += shift;
                    }
                    MessageObject.addEntitiesToText(builder, entities, false, true, false, false);
                    Spannable replaced = MessageObject.replaceAnimatedEmoji(builder, entities, layout.subtitleView.getPaint().getFontMetricsInt());
                    subtitle = replaced != null ? replaced : builder;
                } catch (Exception e) {
                    FileLog.e(e);
                    subtitle = builder;
                } finally {
                    for (TLRPC.MessageEntity entity : entities) {
                        entity.offset -= shift;
                    }
                }
            } else {
                Spannable replaced = MessageObject.replaceAnimatedEmoji(builder, null, layout.subtitleView.getPaint().getFontMetricsInt());
                subtitle = replaced != null ? replaced : builder;
            }
        } else {
            subtitle = LocaleController.getString(R.string.InAppNotificationNewMessage);
        }
        if (TextUtils.isEmpty(subtitle)) {
            subtitle = LocaleController.getString(R.string.InAppNotificationNewMessage);
        }

        layout.textView.setText(title);
        layout.textView.setSingleLine(true);
        layout.textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        layout.textView.setMaxLines(1);
        layout.textView.setEllipsize(TruncateAt.END);
        layout.textView.setTypeface(AndroidUtilities.bold());

        layout.subtitleView.setText(subtitle);
        layout.subtitleView.setSingleLine(lines == 1);
        layout.subtitleView.setMaxLines(lines);
        layout.subtitleView.setEllipsize(TruncateAt.END);
        layout.subtitleView.setTextColor(Theme.getColor(Theme.key_chats_message, resourcesProvider));

        FrameLayout container = getOverlay(fragment.getParentActivity(), top);
        if (container == null) {
            return;
        }

        Bulletin.UndoButton button = null;
        if (!testMode) {
            final MessageObject actionMessage = message;
            int action = ExteraConfig.getInAppNotificationAction();
            if (action < ACTION_READ || action > ACTION_REPLY) {
                action = ACTION_READ;
            }
            if (action == ACTION_REPLY) {
                button = new Bulletin.UndoButton(context, true, resourcesProvider);
                button.setText(LocaleController.getString(R.string.InAppNotificationActionReply));
                button.setOnClickListener(v -> {
                    if (currentBulletin != null) {
                        currentBulletin.hide();
                    }
                    showReplyDialog(actionMessage);
                });
            } else {
                int finalAction = action;
                button = new Bulletin.UndoButton(context, true, resourcesProvider);
                CharSequence buttonText = LocaleController.getString(R.string.InAppNotificationActionRead);
                if (action == ACTION_REACTION) {
                    ReactionsLayoutInBubble.VisibleReaction reaction = getDoubleTapReaction();
                    if (reaction != null) {
                        buttonText = reaction.toCharSequence(button.undoTextView.getPaint().getFontMetricsInt());
                    } else {
                        finalAction = ACTION_READ;
                    }
                }
                button.setText(buttonText);
                int clickAction = finalAction;
                button.setUndoAction(() -> {
                    stopSound();
                    if (clickAction == ACTION_READ) {
                        markAsRead(actionMessage);
                    } else {
                        markAsRead(actionMessage);
                        setReaction(actionMessage);
                    }
                });
            }
            layout.setButton(button);
        }

        Bulletin bulletin = Bulletin.make(container, layout, getDuration());
        currentBulletin = bulletin;
        boolean openOnTap = !testMode && ExteraConfig.getInAppNotificationOpenOnTap();
        if (openOnTap && message != null) {
            layout.setOnClickListener(v -> {
                openChat(message);
                bulletin.hide();
            });
        }
        if (ExteraConfig.getInAppNotificationBlurAnimation()) {
            bulletin.allowBlur();
        }

        applyBackground(layout, container, fragment);
        bulletin.setOnHideListener(() -> {
            // Only the bulletin that is still current may release the layer. If a newer
            // bulletin replaced this one, the layer is already in use by it.
            if (currentBulletin == bulletin) {
                currentBulletin = null;
                stopSound();
                if (Bulletin.getVisibleBulletin() == null || Bulletin.getVisibleBulletin() == bulletin) {
                    releaseOverlay();
                }
            }
        });
        bulletin.show(top);
    }

    private void applyBackground(UsersLayout layout, FrameLayout container, BaseFragment fragment) {
        int transparency = Math.max(0, Math.min(100, ExteraConfig.getInAppNotificationTransparency()));
        if (ExteraConfig.getInAppNotificationLiquidGlass() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                if (applyLiquidGlass(layout, container, fragment, transparency)) {
                    return;
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Theme.getColor(Theme.key_undo_background, fragment.getResourceProvider()));
        drawable.setAlpha((int) (255 * (100 - transparency) / 100f));
        drawable.setCornerRadius(dp(16));
        layout.setCustomBackground(drawable);
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private boolean applyLiquidGlass(UsersLayout layout, FrameLayout container, BaseFragment fragment, int transparency) {
        Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return false;
        }
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup) || content.getWidth() <= 0 || content.getHeight() <= 0) {
            return false;
        }
        final ViewGroup contentGroup = (ViewGroup) content;
        GlassSourceRenderNode source = new GlassSourceRenderNode(null);
        source.setupRenderer(new RenderNodeWithHash.Renderer() {
            @Override
            public void renderNodeUpdateDisplayList(Canvas canvas) {
                int oldVisibility = container.getVisibility();
                try {
                    if (container.getParent() == contentGroup && oldVisibility == View.VISIBLE) {
                        container.setVisibility(View.INVISIBLE);
                    }
                    contentGroup.draw(canvas);
                } finally {
                    container.setVisibility(oldVisibility);
                }
            }

            @Override
            public void renderNodeCalculateHash(IBlur3Hash hash) {
                hash.add(contentGroup.getWidth());
                hash.add(contentGroup.getHeight());
                hash.add(contentGroup.getDrawingTime());
            }
        });
        source.setSize(content.getWidth(), content.getHeight());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ExteraConfig.getInAppNotificationGlassBlur()) {
            source.setBlur(dp(24));
        }
        source.updateDisplayListIfNeeded();

        ViewPositionWatcher watcher = new ViewPositionWatcher(contentGroup);
        BlurredBackgroundDrawableViewFactory factory = new BlurredBackgroundDrawableViewFactory(watcher, contentGroup, source);
        factory.setLiquidGlassEffectAllowed(true);
        BlurredBackgroundDrawable drawable = factory.create(layout);
        if (drawable == null) {
            return false;
        }
        float alpha = Math.max(0f, Math.min(1f, (100 - transparency) / 100f));
        drawable.setColorProvider(new BlurredBackgroundColorProviderThemed(fragment.getResourceProvider(), Theme.key_undo_background, alpha));
        drawable.setRadius(dp(16));
        layout.setCustomBackground(drawable);
        layout.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                layout.removeOnAttachStateChangeListener(this);
                watcher.shutdown();
            }
        });
        return true;
    }

    private FrameLayout getOverlay(Activity activity, boolean top) {
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) {
            return null;
        }
        if (overlay == null || overlayHost != content) {
            releaseOverlay();
            FrameLayout layer = new FrameLayout(activity);
            layer.setClipChildren(false);
            layer.setClipToPadding(false);
            ((ViewGroup) content).addView(layer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Bulletin.addDelegate(layer, delegate);
            overlay = layer;
            overlayHost = content;
        }
        int topMargin = Math.max(0, Math.min(100, ExteraConfig.getInAppNotificationTopMargin()));
        int bottomMargin = Math.max(0, Math.min(100, ExteraConfig.getInAppNotificationBottomMargin()));
        int topPadding = AndroidUtilities.statusBarHeight + dp(topMargin);
        int bottomPadding = top ? 0 : getBottomInset(content) + dp(bottomMargin);
        overlay.setPadding(0, topPadding, 0, bottomPadding);
        overlay.bringToFront();
        return overlay;
    }

    private int getBottomInset(View view) {
        android.graphics.Rect rect = new android.graphics.Rect();
        view.getWindowVisibleDisplayFrame(rect);
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        return Math.max(0, location[1] + view.getHeight() - rect.bottom);
    }

    private void releaseOverlay() {
        if (overlay != null) {
            try {
                Bulletin.removeDelegate(overlay);
                if (overlay.getParent() instanceof ViewGroup) {
                    ((ViewGroup) overlay.getParent()).removeView(overlay);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        overlay = null;
        overlayHost = null;
    }

    //endregion

    //region actions

    private ReactionsLayoutInBubble.VisibleReaction getDoubleTapReaction() {
        MediaDataController mediaDataController = MediaDataController.getInstance(currentAccount);
        String reactionString = mediaDataController.getDoubleTapReaction();
        if (TextUtils.isEmpty(reactionString)) {
            return null;
        }
        try {
            if (reactionString.startsWith("animated_")) {
                return ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(reactionString);
            }
            TLRPC.TL_availableReaction reaction = mediaDataController.getReactionsMap().get(reactionString);
            return reaction != null ? ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(reaction) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void markAsRead(MessageObject message) {
        if (message == null) {
            return;
        }
        MessagesController.getInstance(currentAccount).markDialogAsRead(
                message.getDialogId(),
                message.getId(),
                message.getId(),
                0,
                false,
                message.getTopicId(),
                0,
                true,
                0
        );
    }

    private void setReaction(MessageObject message) {
        if (message == null) {
            return;
        }
        ReactionsLayoutInBubble.VisibleReaction reaction = getDoubleTapReaction();
        if (reaction == null) {
            return;
        }
        ReactionsEffectOverlay.removeCurrent(false);
        boolean added = message.selectReaction(reaction, false, true);
        if (added && reaction.emojicon != null) {
            AndroidUtilities.makeAccessibilityAnnouncement(LocaleController.formatString(R.string.AccDescrYouReactedWith, reaction.emojicon));
        }
        ArrayList<ReactionsLayoutInBubble.VisibleReaction> reactions = new ArrayList<>(message.getChoosenReactions());
        SendMessagesHelper.getInstance(currentAccount).sendReaction(message, reactions, reaction, false, false, LaunchActivity.getLastFragment(), null);
    }

    private void openChat(MessageObject message) {
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null) {
            return;
        }
        if (fragment.getParentActivity() instanceof LaunchActivity && currentAccount != UserConfig.selectedAccount) {
            ((LaunchActivity) fragment.getParentActivity()).switchToAccount(currentAccount, true);
            fragment = LaunchActivity.getLastFragment();
            if (fragment == null) {
                return;
            }
        }
        long dialogId = message.getDialogId();
        int messageId = message.getId();
        if (dialogId > 0) {
            android.os.Bundle bundle = new android.os.Bundle();
            bundle.putLong("user_id", dialogId);
            if (messageId != 0) {
                bundle.putInt("message_id", messageId);
            }
            fragment.presentFragment(new org.telegram.ui.ChatActivity(bundle));
        } else {
            TLRPC.Chat chat = MessagesController.getInstance(currentAccount).getChat(-dialogId);
            long topicId = message.getTopicId();
            if (chat != null && ChatObject.isForum(chat) && topicId != 0 && messageId != 0) {
                TLRPC.TL_forumTopic topic = MessagesController.getInstance(currentAccount).getTopicsController().findTopic(-dialogId, topicId);
                if (topic != null) {
                    ForumUtilities.openTopic(fragment, -dialogId, topic, messageId);
                    return;
                }
            }
            android.os.Bundle bundle = new android.os.Bundle();
            bundle.putLong("chat_id", -dialogId);
            if (messageId != 0) {
                bundle.putInt("message_id", messageId);
            }
            fragment.presentFragment(new org.telegram.ui.ChatActivity(bundle));
        }
    }

    private void showReplyDialog(MessageObject message) {
        if (message == null) {
            return;
        }
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null) {
            return;
        }
        Context context = fragment.getContext();
        EditTextBoldCursor editText = new EditTextBoldCursor(context);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        editText.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint));
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated));
        editText.setCursorSize(dp(20));
        editText.setCursorWidth(1.5f);
        editText.setHint(LocaleController.getString(R.string.Message));
        editText.setPadding(0, dp(4), 0, dp(4));
        FrameLayout container = new FrameLayout(context);
        container.setPadding(dp(24), dp(6), dp(24), 0);
        container.addView(editText, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(LocaleController.getString(R.string.InAppNotificationActionReply));
        builder.setView(container);
        builder.setPositiveButton(LocaleController.getString(R.string.Send), (dialog, which) -> sendReply(message, editText.getText().toString()));
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            editText.requestFocus();
            AndroidUtilities.showKeyboard(editText);
        });
        fragment.showDialog(dialog);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }

    private void sendReply(MessageObject message, String text) {
        if (TextUtils.isEmpty(text) || TextUtils.isEmpty(text.trim())) {
            return;
        }
        MessageObject replyToTopMsg = null;
        try {
            long dialogId = message.getDialogId();
            long topicId = message.getTopicId();
            if (topicId != 0) {
                boolean forum = false;
                if (dialogId < 0) {
                    TLRPC.Chat chat = MessagesController.getInstance(currentAccount).getChat(-dialogId);
                    forum = chat != null && ChatObject.isForum(chat);
                } else {
                    TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(dialogId);
                    forum = user != null && user.bot && user.bot_forum_view;
                }
                if (forum) {
                    long chatId = dialogId < 0 ? -dialogId : dialogId;
                    TLRPC.TL_forumTopic topic = MessagesController.getInstance(currentAccount).getTopicsController().findTopic(chatId, topicId);
                    if (topic != null && topic.topicStartMessage != null) {
                        replyToTopMsg = new MessageObject(currentAccount, topic.topicStartMessage, false, false);
                        replyToTopMsg.isTopicMainMessage = true;
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        SendMessagesHelper.SendMessageParams params = SendMessagesHelper.SendMessageParams.of(
                text,
                message.getDialogId(),
                message,
                replyToTopMsg,
                null,
                false,
                null,
                null,
                null,
                true,
                0,
                0,
                null,
                false
        );
        SendMessagesHelper.getInstance(currentAccount).sendMessage(params);
    }

    //endregion

    //region system notifications

    public boolean shouldSuppressNotification(long dialogId) {
        return shouldSuppressNotification(dialogId, 0, false, null);
    }

    public boolean shouldSuppressNotification(long dialogId, long topicId, boolean story, @Nullable MessageObject message) {
        if (!ExteraConfig.getInAppNotifications() || !ExteraConfig.getInAppNotificationIgnoreSystem()) {
            return false;
        }
        if (story || !LaunchActivity.isResumed || ApplicationLoader.mainInterfacePaused) {
            return false;
        }
        long effectiveTopic = topicId;
        if (effectiveTopic == 0 && message != null) {
            effectiveTopic = message.getTopicId();
        }
        BaseFragment lastFragment = LaunchActivity.getLastFragment();
        if (lastFragment instanceof org.telegram.ui.ChatActivity) {
            org.telegram.ui.ChatActivity chatActivity = (org.telegram.ui.ChatActivity) lastFragment;
            if (chatActivity.getDialogId() == dialogId) {
                // The same chat is already open: only the visible topic counts as read,
                // messages in other topics still deserve an in-app notification.
                long openTopicId = chatActivity.getTopicId();
                if (openTopicId == 0 || openTopicId == effectiveTopic) {
                    return false;
                }
            }
        }
        if (ExteraConfig.getInAppNotificationCurrentAccountOnly()
                && UserConfig.getActivatedAccountsCount() > 1
                && currentAccount != UserConfig.selectedAccount) {
            return false;
        }
        for (Source source : loadSources()) {
            if (source.dialogId != dialogId) {
                continue;
            }
            if (source.topicId != 0 && source.topicId != effectiveTopic) {
                continue;
            }
            if (message != null) {
                if (isSourceModeAllowed(source, message)) {
                    return true;
                }
            } else if (source.mode == MODE_ALL) {
                return true;
            }
        }
        return false;
    }

    //endregion
}
