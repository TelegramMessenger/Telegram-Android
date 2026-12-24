package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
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
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final Listener listener;
    private TextView selectedItem;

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

        TextView brand = makeItem("K", "KyloGram", true);
        brand.setTextSize(23);
        brand.setTypeface(AndroidUtilities.bold());
        brand.setTextColor(accentColor());
        addView(brand, itemParams(52));
        
        addGap(12);
        TextView messages = makeItem("✉", "Direct messages", true);
        messages.setOnClickListener(v -> {
            select(messages);
            listener.onMessages();
        });
        addView(messages, itemParams(50));
        selectedItem = messages;
        select(messages);

        addGap(12);
        TextView section = new TextView(context);
        section.setText("SERVERS");
        section.setTextSize(9);
        section.setTypeface(AndroidUtilities.bold());
        section.setTextColor(mutedColor());
        section.setGravity(Gravity.CENTER);
        addView(section, itemParams(24));

        int shown = 0;
        for (int i = 0; i < folders.size() && shown < 7; i++) {
            MessagesController.DialogFilter folder = folders.get(i);
            if (folder == null || folder.isDefault()) {
                continue;
            }
            final int folderId = folder.id;
            String name = folder.name == null ? "•" : folder.name.toString().trim();
            String icon = name.isEmpty() ? "•" : name.substring(0, 1).toUpperCase();
            TextView folderItem = makeItem(icon, name, false);
            folderItem.setOnClickListener(v -> {
                select(folderItem);
                listener.onFolder(folderId);
            });
            addView(folderItem, itemParams(48));
            shown++;
        }

        TextView add = makeItem("+", "Manage folders", false);
        add.setTextSize(24);
        add.setOnClickListener(v -> listener.onSettings());
        addView(add, itemParams(48));

        View spacer = new View(context);
        addView(spacer, new LayoutParams(1, 0, 1f));

        String profileLabel = "◉\n" + (profileName == null ? "Profile" : profileName)
                + (username == null || username.isEmpty() ? "" : "\n@" + username);
        TextView profile = makeItem(profileLabel, "Your profile: " + profileLabel.replace('\n', ' '), false);
        profile.setTextSize(9);
        profile.setMaxLines(3);
        profile.setEllipsize(android.text.TextUtils.TruncateAt.END);
        profile.setOnClickListener(v -> {
            select(profile);
            listener.onProfile();
        });
        addView(profile, itemParams(62));

        TextView settings = makeItem("⚙", "Settings", false);
        settings.setOnClickListener(v -> listener.onSettings());
        addView(settings, itemParams(48));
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
        view.setBackground(roundRect(brand ? 17 : 15, brand ? accentColor() & 0x22ffffff | 0x22000000 : Color.TRANSPARENT));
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
