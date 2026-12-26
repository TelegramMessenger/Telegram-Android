package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import androidx.core.graphics.drawable.DrawableCompat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.DialogObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;

import java.util.ArrayList;

/**
 * KyloGram's persistent mobile navigation rail.
 *
 * Telegram dialogs and folders remain the source of truth; this view only
 * changes how users move between them.
 */
public final class KyloGramNavigationRail extends LinearLayout {

    public interface Listener {
        void onMessages();
        void onFolder(int folderId);
        void onDialog(long dialogId);
        void onProfile();
        void onSettings();
        void onManageFolders();
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final Listener listener;
    private View selectedItem;
    private TextView messagesItem;
    private TextView brandItem;
    private TextView sectionItem;
    private FrameLayout profileItem;
    private BackupImageView profileAvatar;
    private TextView settingsItem;
    private LinearLayout folderItems;
    private LinearLayout spaceItems;
    private int selectedFolderId;
    private long selectedDialogId;

    public KyloGramNavigationRail(@NonNull Context context,
                                  Theme.ResourcesProvider resourcesProvider,
                                  @NonNull ArrayList<MessagesController.DialogFilter> folders,
                                  String profileName,
                                  String username,
                                  @NonNull Listener listener) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.listener = listener;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(10), AndroidUtilities.dp(8), AndroidUtilities.dp(10));
        setBackgroundColor(surfaceColor());

        brandItem = makeItem("K", "KyloGram home", true);
        brandItem.setTextSize(24);
        brandItem.setTypeface(AndroidUtilities.bold());
        brandItem.setTextColor(accentColor());
        brandItem.setOnClickListener(v -> {
            selectedFolderId = 0;
            select(messagesItem);
            listener.onMessages();
        });
        addView(brandItem, itemParams(38));
        
        addGap(12);
        messagesItem = makeItem("", "Direct messages", true);
        setIcon(messagesItem, android.R.drawable.ic_dialog_email);
        messagesItem.setOnClickListener(v -> {
            selectedFolderId = 0;
            select(messagesItem);
            listener.onMessages();
        });
        addView(messagesItem, itemParams(50));
        selectedItem = messagesItem;
        select(messagesItem);

        addGap(12);
        sectionItem = new TextView(context);
        sectionItem.setText("SPACES");
        sectionItem.setTextSize(9);
        sectionItem.setTypeface(AndroidUtilities.bold());
        sectionItem.setTextColor(mutedColor());
        sectionItem.setGravity(Gravity.CENTER);
        addView(sectionItem, itemParams(24));

        folderItems = new LinearLayout(context);
        folderItems.setOrientation(VERTICAL);
        spaceItems = folderItems;
        ScrollView foldersScroll = new ScrollView(context);
        foldersScroll.setFillViewport(false);
        foldersScroll.setVerticalScrollBarEnabled(false);
        foldersScroll.addView(folderItems, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(foldersScroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        updateFolders(folders);

        TextView add = makeItem("", "Manage spaces", false);
        setIcon(add, android.R.drawable.ic_input_add);
        add.setOnClickListener(v -> listener.onManageFolders());
        addView(add, itemParams(48));

        profileItem = new FrameLayout(context);
        profileItem.setFocusable(true);
        profileItem.setClickable(true);
        profileAvatar = new BackupImageView(context);
        profileAvatar.setRoundRadius(AndroidUtilities.dp(19));
        TLRPC.User currentUser = UserConfig.getInstance(UserConfig.selectedAccount).getCurrentUser();
        AvatarDrawable profileDrawable = new AvatarDrawable(currentUser);
        profileAvatar.setForUserOrChat(currentUser, profileDrawable);
        profileItem.addView(profileAvatar, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(40), AndroidUtilities.dp(40), Gravity.CENTER));
        profileItem.setContentDescription("Your profile: " + (profileName == null ? "Profile" : profileName)
                + (username == null || username.isEmpty() ? "" : " @" + username));
        profileItem.setBackground(roundRect(15, Color.TRANSPARENT));
        profileItem.setOnClickListener(v -> {
            select(profileItem);
            listener.onProfile();
        });
        addView(profileItem, itemParams(48));

        settingsItem = makeItem("", "App settings", false);
        setIcon(settingsItem, android.R.drawable.ic_menu_preferences);
        settingsItem.setOnClickListener(v -> {
            select(settingsItem);
            listener.onSettings();
        });
        addView(settingsItem, itemParams(48));
    }

    public void updateFolders(ArrayList<MessagesController.DialogFilter> folders) {
        if (folderItems == null) {
            return;
        }
        folderItems.removeAllViews();
        MessagesController controller = MessagesController.getInstance(UserConfig.selectedAccount);
        ArrayList<TLRPC.Dialog> spaces = new ArrayList<>();
        for (int i = 0; i < controller.dialogs_dict.size(); i++) {
            TLRPC.Dialog dialog = controller.dialogs_dict.valueAt(i);
            if (dialog == null || !DialogObject.isChatDialog(dialog.id)) {
                continue;
            }
            TLRPC.Chat chat = controller.getChat(-dialog.id);
            if (chat == null || chat.left || chat.kicked) {
                continue;
            }
            spaces.add(dialog);
        }
        spaces.sort((first, second) -> Long.compare(second.last_message_date, first.last_message_date));
        for (TLRPC.Dialog dialog : spaces) {
            TLRPC.Chat chat = controller.getChat(-dialog.id);
            String name = chat.title == null ? "Group" : chat.title.trim();
            FrameLayout spaceItem = new FrameLayout(getContext());
            spaceItem.setTag(dialog.id);
            spaceItem.setFocusable(true);
            spaceItem.setClickable(true);
            spaceItem.setContentDescription(name);
            spaceItem.setBackground(roundRect(15, Color.TRANSPARENT));
            BackupImageView avatar = new BackupImageView(getContext());
            avatar.setRoundRadius(AndroidUtilities.dp(16));
            AvatarDrawable avatarDrawable = new AvatarDrawable();
            avatarDrawable.setInfo(chat);
            avatar.getImageReceiver().setForUserOrChat(chat, avatarDrawable);
            FrameLayout.LayoutParams avatarParams = new FrameLayout.LayoutParams(AndroidUtilities.dp(40), AndroidUtilities.dp(40), Gravity.CENTER);
            spaceItem.addView(avatar, avatarParams);
            spaceItem.setOnClickListener(v -> {
                selectedFolderId = -1;
                select(spaceItem);
                listener.onDialog(dialog.id);
            });
            folderItems.addView(spaceItem, itemParams(48));
            if (selectedDialogId == dialog.id) {
                select(spaceItem);
            }
        }
    }

    public void setSelectedDialog(long dialogId) {
        selectedDialogId = dialogId;
        if (folderItems == null) {
            return;
        }
        for (int i = 0; i < folderItems.getChildCount(); i++) {
            View child = folderItems.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof Long && ((Long) tag) == dialogId) {
                select(child);
                return;
            }
        }
    }

    public void updateProfile(TLRPC.User user) {
        if (profileAvatar != null) {
            profileAvatar.setForUserOrChat(user, new AvatarDrawable(user));
            String name = user == null ? "Profile" : org.telegram.messenger.UserObject.getUserName(user);
            String handle = user != null && user.username != null && !user.username.isEmpty() ? " @" + user.username : "";
            profileItem.setContentDescription("Your profile: " + name + handle);
        }
    }

    public void setSelectedFolder(int folderId) {
        selectedFolderId = Math.max(0, folderId);
        if (selectedFolderId == 0) {
            selectedDialogId = 0;
            select(messagesItem);
            return;
        }
        for (int i = 0; i < folderItems.getChildCount(); i++) {
            View child = folderItems.getChildAt(i);
            if (child instanceof TextView) {
                TextView item = (TextView) child;
                if (item.getTag() instanceof Integer && ((Integer) item.getTag()) == selectedFolderId) {
                    select(item);
                    return;
                }
            }
        }
    }

    public void updateColors() {
        setBackgroundColor(surfaceColor());
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child == brandItem) {
                ((TextView) child).setTextColor(accentColor());
                child.setBackground(roundRect(17, accentSurfaceColor()));
            } else if (child == sectionItem) {
                ((TextView) child).setTextColor(mutedColor());
            } else if (child == selectedItem) {
                child.setBackground(roundRect(15, accentColor()));
                if (child instanceof TextView) updateIconTint((TextView) child, Color.WHITE);
            } else if (child == profileItem) {
                child.setBackground(roundRect(15, Color.TRANSPARENT));
            } else if (child instanceof TextView) {
                TextView textView = (TextView) child;
                textView.setTextColor(textColor());
                updateIconTint(textView, textColor());
                child.setBackground(roundRect(15, Color.TRANSPARENT));
            }
        }
        for (int i = 0; i < folderItems.getChildCount(); i++) {
            View child = folderItems.getChildAt(i);
            if (child == selectedItem) child.setBackground(roundRect(15, accentColor()));
            else child.setBackground(roundRect(15, Color.TRANSPARENT));
        }
    }

    private void addGap(int heightDp) {
        addView(new View(getContext()), new LayoutParams(1, AndroidUtilities.dp(heightDp)));
    }

    private LayoutParams itemParams(int heightDp) {
        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, AndroidUtilities.dp(heightDp));
        params.bottomMargin = AndroidUtilities.dp(4);
        return params;
    }

    private TextView makeItem(String label, String description, boolean brand) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextSize(brand ? 21 : 19);
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setTextColor(brand ? accentColor() : textColor());
        view.setContentDescription(description);
        view.setBackground(roundRect(brand ? 17 : 15, brand ? accentSurfaceColor() : Color.TRANSPARENT));
        view.setIncludeFontPadding(false);
        view.setFocusable(true);
        view.setClickable(true);
        return view;
    }

    private void setIcon(TextView view, int resourceId) {
        Drawable icon = DrawableCompat.wrap(getResources().getDrawable(resourceId).mutate());
        DrawableCompat.setTint(icon, textColor());
        icon.setBounds(0, 0, AndroidUtilities.dp(23), AndroidUtilities.dp(23));
        view.setCompoundDrawables(null, icon, null, null);
        view.setCompoundDrawablePadding(0);
        view.setPadding(0, 0, 0, 0);
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER);
    }

    private void updateIconTint(TextView view, int color) {
        for (Drawable icon : view.getCompoundDrawables()) {
            if (icon != null) DrawableCompat.setTint(icon, color);
        }
    }

    private void select(View view) {
        if (selectedItem != null) {
            if (selectedItem instanceof TextView) {
                TextView oldSelected = (TextView) selectedItem;
                oldSelected.setTextColor(textColor());
                updateIconTint(oldSelected, textColor());
            }
            selectedItem.setBackground(roundRect(15, Color.TRANSPARENT));
        }
        selectedItem = view;
        if (view instanceof TextView) {
            TextView textView = (TextView) view;
            textView.setTextColor(Color.WHITE);
            updateIconTint(textView, Color.WHITE);
        }
        view.setBackground(roundRect(15, accentColor()));
        view.setElevation(AndroidUtilities.dp(3));
    }

    private GradientDrawable roundRect(int radius, int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(AndroidUtilities.dp(radius));
        return drawable;
    }

    private int surfaceColor() {
        return Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
    }

    private int textColor() {
        return Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
    }

    private int mutedColor() {
        return Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
    }

    private int accentColor() {
        return Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
    }

    private int accentSurfaceColor() {
        return (accentColor() & 0x00FFFFFF) | 0x18000000;
    }
}
