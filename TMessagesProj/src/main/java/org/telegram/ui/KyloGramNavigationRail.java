package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.Theme;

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
        void onProfile();
        void onSettings();
        void onManageFolders();
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final Listener listener;
    private TextView selectedItem;
    private TextView messagesItem;
    private TextView brandItem;
    private TextView sectionItem;
    private TextView profileItem;
    private TextView settingsItem;
    private LinearLayout folderItems;
    private int selectedFolderId;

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

        brandItem = makeItem("KYLOGRAM", "KyloGram home", true);
        brandItem.setTextSize(10.5f);
        brandItem.setTypeface(AndroidUtilities.bold());
        brandItem.setTextColor(accentColor());
        brandItem.setOnClickListener(v -> {
            selectedFolderId = 0;
            select(messagesItem);
            listener.onMessages();
        });
        addView(brandItem, itemParams(38));
        
        addGap(12);
        messagesItem = makeItem("DM", "Direct messages", true);
        messagesItem.setTextSize(13);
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
        sectionItem.setText("YOUR SPACES");
        sectionItem.setTextSize(9);
        sectionItem.setTypeface(AndroidUtilities.bold());
        sectionItem.setTextColor(mutedColor());
        sectionItem.setGravity(Gravity.CENTER);
        addView(sectionItem, itemParams(24));

        folderItems = new LinearLayout(context);
        folderItems.setOrientation(VERTICAL);
        ScrollView foldersScroll = new ScrollView(context);
        foldersScroll.setFillViewport(false);
        foldersScroll.setVerticalScrollBarEnabled(false);
        foldersScroll.addView(folderItems, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(foldersScroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        updateFolders(folders);

        TextView add = makeItem("+", "Add a space", false);
        add.setTextSize(24);
        add.setOnClickListener(v -> listener.onManageFolders());
        addView(add, itemParams(48));

        profileItem = makeItem("◉", "Your profile: " + (profileName == null ? "Profile" : profileName)
                + (username == null || username.isEmpty() ? "" : " @" + username), false);
        profileItem.setTextSize(20);
        profileItem.setOnClickListener(v -> {
            select(profileItem);
            listener.onProfile();
        });
        addView(profileItem, itemParams(62));

        settingsItem = makeItem("⚙", "Settings", false);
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
        if (folders == null) {
            folders = new ArrayList<>();
        }
        int shown = 0;
        boolean selectedFolderFound = false;
        for (int i = 0; i < folders.size(); i++) {
            MessagesController.DialogFilter folder = folders.get(i);
            if (folder == null || folder.isDefault()) {
                continue;
            }
            final int folderIndex = i;
            String name = folder.name == null ? "•" : folder.name.toString().trim();
            String icon = name.isEmpty() ? "•" : name.substring(0, 1).toUpperCase();
            TextView folderItem = makeItem(icon, name, false);
            folderItem.setTextSize(18);
            folderItem.setTag(folderIndex);
            folderItem.setOnClickListener(v -> {
                selectedFolderId = folderIndex;
                select(folderItem);
                listener.onFolder(folderIndex);
            });
            folderItems.addView(folderItem, itemParams(48));
            if (folderIndex == selectedFolderId) {
                select(folderItem);
                selectedFolderFound = true;
            }
            shown++;
        }
        if (selectedFolderId != 0 && !selectedFolderFound) {
            selectedFolderId = 0;
            select(messagesItem);
        }
    }


    public void setSelectedFolder(int folderIndex) {
        selectedFolderId = Math.max(0, folderIndex);
        if (selectedFolderId == 0) {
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
            if (!(child instanceof TextView)) {
                continue;
            }
            TextView item = (TextView) child;
            if (item == brandItem) {
                item.setTextColor(accentColor());
            } else if (item == sectionItem) {
                item.setTextColor(mutedColor());
            } else if (item == selectedItem) {
                item.setTextColor(Color.WHITE);
                item.setBackground(roundRect(15, accentColor()));
            } else {
                item.setTextColor(textColor());
                item.setBackground(roundRect(15, Color.TRANSPARENT));
            }
        }
        for (int i = 0; i < folderItems.getChildCount(); i++) {
            View child = folderItems.getChildAt(i);
            if (child instanceof TextView) {
                TextView item = (TextView) child;
                if (item == selectedItem) {
                    item.setTextColor(Color.WHITE);
                    item.setBackground(roundRect(15, accentColor()));
                } else {
                    item.setTextColor(textColor());
                    item.setBackground(roundRect(15, Color.TRANSPARENT));
                }
            }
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
        view.setBackground(roundRect(brand ? 17 : 15, brand ? 0x18E53945 : Color.TRANSPARENT));
        view.setIncludeFontPadding(false);
        view.setFocusable(true);
        view.setClickable(true);
        return view;
    }

    private void select(TextView view) {
        if (selectedItem != null) {
            selectedItem.setTextColor(textColor());
            selectedItem.setBackground(roundRect(15, Color.TRANSPARENT));
        }
        selectedItem = view;
        view.setTextColor(Color.WHITE);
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
        return 0xFFE53945;
    }
}
