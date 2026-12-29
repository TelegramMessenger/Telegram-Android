package org.telegram.ui;

import android.content.Context;
import android.app.Activity;
import android.content.Intent;
import android.media.MediaRecorder;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.lan.LanClientManager;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Components.BulletinFactory;

import java.util.ArrayList;
import java.util.List;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class LanChatActivity extends BaseFragment {
    private LanClientManager client;
    private TextView messagesView;
    private EditText input;
    private TextView starsText;
    private MediaRecorder voiceRecorder;
    private File voiceFile;
    private static final int PICK_PHOTO = 701;
    private static final int PICK_VIDEO = 702;
    private static final int PICK_FILE = 703;
    private static final int PICK_STICKER = 704;
    private static final int PICK_VIDEO_MESSAGE = 705;
    private static final int PICK_AVATAR = 706;
    private String pendingAvatarMediaId;
    private boolean pollingEnabled = true;
    private final Runnable polling = new Runnable() {
        @Override
        public void run() {
            if (!pollingEnabled) {
                return;
            }
            reload();
            AndroidUtilities.runOnUIThread(this, 3000);
        }
    };

    @Override
    public boolean onFragmentCreate() {
        client = LanClientManager.getInstance();
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setTitle("LAN chat");
        actionBar.setBackButtonImage(org.telegram.messenger.R.drawable.ic_ab_back);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        ScrollView scrollView = new ScrollView(context);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        messagesView = new TextView(context);
        messagesView.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(12));
        messagesView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        messagesView.setTextSize(16);
        scrollView.addView(messagesView);
        root.addView(scrollView);

        starsText = new TextView(context);
        starsText.setText("Stars: loading...");
        starsText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        starsText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        starsText.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(8));
        starsText.setOnClickListener(v -> showStarsMenu());
        root.addView(starsText);

        LinearLayout composer = new LinearLayout(context);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));

        TextView attach = new TextView(context);
        attach.setText("+");
        attach.setGravity(Gravity.CENTER);
        attach.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        attach.setTextSize(24);
        attach.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        attach.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(8));
        attach.setOnClickListener(v -> showAttachmentMenu());
        composer.addView(attach);

        input = new EditText(context);
        input.setHint("Message");
        input.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        composer.addView(input);

        TextView send = new TextView(context);
        send.setText("Send");
        send.setGravity(Gravity.CENTER);
        send.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        send.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        send.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12), AndroidUtilities.dp(12));
        send.setOnClickListener(v -> send());
        composer.addView(send);
        root.addView(composer);

        fragmentView = root;
        reload();
        reloadStars();
        polling.run();
        return fragmentView;
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            try {
                client.sendMessage(text);
                AndroidUtilities.runOnUIThread(() -> {
                    input.setText("");
                    reload();
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void reload() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                List<LanClientManager.Message> messages = client.getMessages();
                StringBuilder text = new StringBuilder();
                for (LanClientManager.Message message : messages) {
                    text.append(message.name).append(": ");
                    if ("gift".equals(message.kind)) {
                        text.append("[Gift] ").append(message.giftName).append('\n');
                    } else if ("sticker".equals(message.kind)) {
                        text.append(message.text == null || message.text.isEmpty() ? "[Sticker]" : message.text).append('\n');
                    } else if ("voice".equals(message.kind)) {
                        text.append("[Voice]");
                        appendDuration(text, message.duration);
                        appendMediaLink(text, message);
                    } else if ("video_message".equals(message.kind)) {
                        text.append("[Video message]");
                        appendDuration(text, message.duration);
                        appendMediaLink(text, message);
                    } else if ("photo".equals(message.kind)) {
                        text.append("[Photo] ").append(mediaName(message)).append('\n');
                        appendMediaLink(text, message);
                    } else if ("video".equals(message.kind)) {
                        text.append("[Video] ").append(mediaName(message)).append('\n');
                        appendMediaLink(text, message);
                    } else if ("file".equals(message.kind)) {
                        text.append("[File] ").append(mediaName(message)).append('\n');
                        appendMediaLink(text, message);
                    } else {
                        text.append(message.text).append('\n');
                    }
                }
                AndroidUtilities.runOnUIThread(() -> messagesView.setText(text.toString()));
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> messagesView.setText("Cannot load messages: " + e.getMessage()));
            }
        });
    }

    private void appendDuration(StringBuilder text, long duration) {
        if (duration > 0) {
            text.append(" ").append(duration).append("s");
        }
        text.append('\n');
    }

    private void appendMediaLink(StringBuilder text, LanClientManager.Message message) {
        if (message.mediaId != null) {
            text.append(client.getServerUrl()).append("/api/media/").append(message.mediaId).append('\n');
        }
    }

    private String mediaName(LanClientManager.Message message) {
        return message.mediaName == null || message.mediaName.isEmpty() ? "media" : message.mediaName;
    }

    private void showAttachmentMenu() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("LAN attachment");
        CharSequence[] items = {
                "Sticker",
                "Voice message",
                "Video message",
                "Photo",
                "Video",
                "File",
                "Gift"
        };
        builder.setItems(items, (dialog, which) -> {
            switch (which) {
                case 0:
                    showStickerMenu();
                    break;
                case 1:
                    startVoiceRecording();
                    break;
                case 2:
                    pickMedia(PICK_VIDEO_MESSAGE, "video/*");
                    break;
                case 3:
                    pickMedia(PICK_PHOTO, "image/*");
                    break;
                case 4:
                    pickMedia(PICK_VIDEO, "video/*");
                    break;
                case 5:
                    pickMedia(PICK_FILE, "*/*");
                    break;
                case 6:
                    showGiftMenu();
                    break;
            }
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void showStickerMenu() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Sticker");
        CharSequence[] stickers = {"⭐", "❤️", "😂", "👍", "🎉"};
        builder.setItems(stickers, (dialog, which) -> sendSticker(stickers[which].toString()));
        builder.setNeutralButton("Sticker file", (dialog, which) -> pickMedia(PICK_STICKER, "image/*"));
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void showGiftMenu() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                List<LanClientManager.Gift> gifts = client.getGifts();
                CharSequence[] labels = new CharSequence[gifts.size()];
                for (int i = 0; i < gifts.size(); i++) {
                    LanClientManager.Gift gift = gifts.get(i);
                    labels[i] = gift.emoji + " " + gift.name + " - " + gift.price + " Stars";
                }
                AndroidUtilities.runOnUIThread(() -> {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                    builder.setTitle("Gift");
                    builder.setItems(labels, (dialog, which) -> sendGift(gifts.get(which).name));
                    builder.setNegativeButton("Cancel", null);
                    showDialog(builder.create());
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void showStarsMenu() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("LocalGram Stars");
        CharSequence[] items = {"Show balance", "Transfer Stars", "Transaction history", "Edit profile", "Groups and channels"};
        builder.setItems(items, (dialog, which) -> {
            if (which == 0) {
                reloadStars();
            } else if (which == 1) {
                showTransferDialog();
            } else if (which == 2) {
                showStarsHistory();
            } else if (which == 3) {
                showProfileDialog();
            } else {
                showCommunitiesDialog();
            }
        });
        builder.setNegativeButton("Close", null);
        showDialog(builder.create());
    }

    private void reloadStars() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                com.google.gson.JsonObject balance = client.getStarsBalance();
                long stars = balance.get("balance").getAsLong();
                AndroidUtilities.runOnUIThread(() -> starsText.setText("⭐ Stars: " + stars));
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> starsText.setText("⭐ Stars unavailable"));
            }
        });
    }

    private void showTransferDialog() {
        Context context = getContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = AndroidUtilities.dp(16);
        layout.setPadding(padding, padding / 2, padding, 0);
        EditText recipient = new EditText(context);
        recipient.setHint("Recipient name");
        layout.addView(recipient);
        EditText amount = new EditText(context);
        amount.setHint("Amount");
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layout.addView(amount);
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Transfer Stars");
        builder.setView(layout);
        builder.setPositiveButton("Send", (dialog, which) -> {
            try {
                long value = Long.parseLong(amount.getText().toString().trim());
                Utilities.globalQueue.postRunnable(() -> {
                    try {
                        com.google.gson.JsonObject result = client.transferStars(
                                recipient.getText().toString().trim(), value);
                        AndroidUtilities.runOnUIThread(() -> {
                            reloadStars();
                            BulletinFactory.of(this).createSimpleBulletin(
                                    org.telegram.messenger.R.raw.done, "Stars transferred",
                                    result.get("sent").getAsLong() + " Stars").show();
                        });
                    } catch (Exception e) {
                        AndroidUtilities.runOnUIThread(() ->
                                BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
                    }
                });
            } catch (Exception ignore) {
                BulletinFactory.of(this).createErrorBulletin("Invalid amount").show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void showStarsHistory() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                String json = client.getStarsHistoryJson();
                AndroidUtilities.runOnUIThread(() -> {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                    builder.setTitle("Stars history");
                    builder.setMessage(json);
                    builder.setPositiveButton("Close", null);
                    showDialog(builder.create());
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void showProfileDialog() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                com.google.gson.JsonObject profile = client.getProfile();
                AndroidUtilities.runOnUIThread(() -> {
                    Context context = getContext();
                    LinearLayout layout = new LinearLayout(context);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    int padding = AndroidUtilities.dp(16);
                    layout.setPadding(padding, padding / 2, padding, 0);
                    EditText name = new EditText(context);
                    name.setHint("Name");
                    name.setText(profile.has("name") ? profile.get("name").getAsString() : "");
                    layout.addView(name);
                    EditText username = new EditText(context);
                    username.setHint("Username");
                    username.setText(profile.has("username") ? profile.get("username").getAsString() : "");
                    layout.addView(username);
                    EditText bio = new EditText(context);
                    bio.setHint("Description");
                    bio.setText(profile.has("bio") ? profile.get("bio").getAsString() : "");
                    layout.addView(bio);
                    TextView avatar = new TextView(context);
                    avatar.setText("Set avatar");
                    avatar.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
                    avatar.setPadding(0, AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12));
                    pendingAvatarMediaId = profile.has("avatarMediaId")
                            ? profile.get("avatarMediaId").getAsString() : null;
                    avatar.setOnClickListener(v -> pickMedia(PICK_AVATAR, "image/*"));
                    layout.addView(avatar);
                    AlertDialog.Builder builder = new AlertDialog.Builder(context);
                    builder.setTitle("LocalGram profile");
                    builder.setView(layout);
                    builder.setPositiveButton("Save", (dialog, which) -> {
                        Utilities.globalQueue.postRunnable(() -> {
                            try {
                                client.updateProfile(
                                        name.getText().toString(),
                                        username.getText().toString(),
                                        bio.getText().toString(),
                                        pendingAvatarMediaId
                                );
                                AndroidUtilities.runOnUIThread(() ->
                                        BulletinFactory.of(this).createSimpleBulletin(
                                                org.telegram.messenger.R.raw.done,
                                                "Profile updated",
                                                null
                                        ).show());
                            } catch (Exception e) {
                                AndroidUtilities.runOnUIThread(() ->
                                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
                            }
                        });
                    });
                    builder.setNegativeButton("Cancel", null);
                    showDialog(builder.create());
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void showCommunitiesDialog() {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                List<LanClientManager.Community> communities = client.getCommunities();
                CharSequence[] items;
                if (communities.isEmpty()) {
                    items = new CharSequence[]{"Create group", "Create channel"};
                } else {
                    items = new CharSequence[communities.size() + 2];
                    for (int i = 0; i < communities.size(); i++) {
                        LanClientManager.Community community = communities.get(i);
                        items[i] = (community.type.equals("channel") ? "# " : "@ ") +
                                community.title +
                                (community.username.isEmpty() ? "" : " @" + community.username);
                    }
                    items[communities.size()] = "Create group";
                    items[communities.size() + 1] = "Create channel";
                }
                AndroidUtilities.runOnUIThread(() -> {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
                    builder.setTitle("Groups and channels");
                    builder.setItems(items, (dialog, which) -> {
                        if (communities.isEmpty()) {
                            showCreateCommunityDialog(which == 0 ? "group" : "channel");
                        } else if (which >= communities.size()) {
                            showCreateCommunityDialog(which == communities.size() ? "group" : "channel");
                        } else {
                            joinCommunity(communities.get(which).id);
                        }
                    });
                    builder.setNegativeButton("Close", null);
                    showDialog(builder.create());
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void joinCommunity(String communityId) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                client.joinCommunity(communityId);
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createSimpleBulletin(
                                org.telegram.messenger.R.raw.done,
                                "Joined",
                                null
                        ).show());
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() ->
                        BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void showCreateCommunityDialog(String type) {
        Context context = getContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = AndroidUtilities.dp(16);
        layout.setPadding(padding, padding / 2, padding, 0);
        EditText title = new EditText(context);
        title.setHint(type.equals("channel") ? "Channel title" : "Group title");
        layout.addView(title);
        EditText username = new EditText(context);
        username.setHint("Username");
        layout.addView(username);
        EditText description = new EditText(context);
        description.setHint("Description");
        layout.addView(description);
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(type.equals("channel") ? "Create channel" : "Create group");
        builder.setView(layout);
        builder.setPositiveButton("Create", (dialog, which) -> {
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    client.createCommunity(
                            type,
                            title.getText().toString(),
                            username.getText().toString(),
                            description.getText().toString()
                    );
                    AndroidUtilities.runOnUIThread(() ->
                            BulletinFactory.of(this).createSimpleBulletin(
                                    org.telegram.messenger.R.raw.done,
                                    type.equals("channel") ? "Channel created" : "Group created",
                                    null
                            ).show());
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() ->
                            BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
                }
            });
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void sendSticker(String sticker) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                client.sendTypedMessage("sticker", null, null, null, 0, 0, null, sticker);
                AndroidUtilities.runOnUIThread(this::reload);
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void sendGift(String gift) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                client.sendTypedMessage("gift", null, null, null, 0, 0, gift, null);
                AndroidUtilities.runOnUIThread(() -> {
                    reload();
                    reloadStars();
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    private void startVoiceRecording() {
        try {
            String name = "lan_voice_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".m4a";
            voiceFile = new File(getContext().getCacheDir(), name);
            voiceRecorder = new MediaRecorder();
            voiceRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            voiceRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            voiceRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            voiceRecorder.setOutputFile(voiceFile.getAbsolutePath());
            voiceRecorder.prepare();
            voiceRecorder.start();
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
            builder.setTitle("Recording voice");
            builder.setMessage("Tap stop to send.");
            builder.setPositiveButton("Stop", (dialog, which) -> finishVoiceRecording());
            builder.setNegativeButton("Cancel", (dialog, which) -> cancelVoiceRecording());
            showDialog(builder.create());
        } catch (Exception e) {
            cancelVoiceRecording();
            BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show();
        }
    }

    private void finishVoiceRecording() {
        try {
            if (voiceRecorder != null) {
                voiceRecorder.stop();
            }
        } catch (Exception ignore) {
        } finally {
            releaseVoiceRecorder();
            if (voiceFile != null && voiceFile.isFile()) {
                uploadMedia(voiceFile, "audio/mp4", "voice", 0);
            }
        }
    }

    private void cancelVoiceRecording() {
        try {
            if (voiceRecorder != null) {
                voiceRecorder.stop();
            }
        } catch (Exception ignore) {
        } finally {
            releaseVoiceRecorder();
        }
    }

    private void releaseVoiceRecorder() {
        if (voiceRecorder != null) {
            try {
                voiceRecorder.release();
            } catch (Exception ignore) {
            }
            voiceRecorder = null;
        }
    }

    private void pickMedia(int requestCode, String mimeType) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, requestCode);
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == PICK_AVATAR) {
            File avatar = copyUriToCache(uri);
            if (avatar == null) {
                BulletinFactory.of(this).createErrorBulletin("Cannot read avatar").show();
                return;
            }
            String mime = getContext().getContentResolver().getType(uri);
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    com.google.gson.JsonObject uploaded = client.uploadMedia(
                            avatar, mime == null ? "image/jpeg" : mime);
                    pendingAvatarMediaId = uploaded.get("mediaId").getAsString();
                    AndroidUtilities.runOnUIThread(() ->
                            BulletinFactory.of(this).createSimpleBulletin(
                                    org.telegram.messenger.R.raw.done,
                                    "Avatar selected",
                                    null
                            ).show());
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() ->
                            BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
                }
            });
            return;
        }
        String kind;
        if (requestCode == PICK_PHOTO) {
            kind = "photo";
        } else if (requestCode == PICK_VIDEO) {
            kind = "video";
        } else if (requestCode == PICK_STICKER) {
            kind = "sticker";
        } else if (requestCode == PICK_VIDEO_MESSAGE) {
            kind = "video_message";
        } else {
            kind = "file";
        }
        File file = copyUriToCache(uri);
        if (file == null) {
            BulletinFactory.of(this).createErrorBulletin("Cannot read selected file").show();
            return;
        }
        String mime = getContext().getContentResolver().getType(uri);
        uploadMedia(file, mime == null ? "application/octet-stream" : mime, kind, 0);
    }

    private File copyUriToCache(Uri uri) {
        try (InputStream input = getContext().getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            String name = getName(uri);
            if (name == null || name.isEmpty()) {
                name = "lan_attachment";
            }
            File file = new File(getContext().getCacheDir(), name);
            try (FileOutputStream output = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) >= 0) {
                    if (count > 0) {
                        output.write(buffer, 0, count);
                    }
                }
            }
            return file;
        } catch (Exception e) {
            return null;
        }
    }

    private String getName(Uri uri) {
        String name = null;
        try (android.database.Cursor cursor = getContext().getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
            }
        } catch (Exception ignore) {
        }
        return name;
    }

    private void uploadMedia(File file, String mime, String kind, long duration) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                String name = file.getName();
                String uploadJson = client.uploadMedia(file, mime).toString();
                com.google.gson.JsonObject uploaded = com.google.gson.JsonParser.parseString(uploadJson).getAsJsonObject();
                String mediaId = uploaded.get("mediaId").getAsString();
                client.sendTypedMessage(kind, mediaId, name, mime, file.length(), duration, null, null);
                AndroidUtilities.runOnUIThread(this::reload);
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(this).createErrorBulletin(e.getMessage()).show());
            }
        });
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        pollingEnabled = false;
        AndroidUtilities.cancelRunOnUIThread(polling);
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        return new ArrayList<>();
    }
}
