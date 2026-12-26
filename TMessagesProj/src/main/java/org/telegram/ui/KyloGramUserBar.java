package org.telegram.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import androidx.core.graphics.drawable.DrawableCompat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;

/** Persistent account identity bar inspired by Discord's mobile You Bar, styled for KyloGram. */
public final class KyloGramUserBar extends LinearLayout {

    private final BackupImageView avatar;
    private final TextView displayName;
    private final TextView username;
    private final View onlineIndicator;
    private final TextView settingsButton;
    private final Theme.ResourcesProvider resourcesProvider;

    public KyloGramUserBar(@NonNull Context context,
                           Theme.ResourcesProvider resourcesProvider,
                           TLRPC.User user,
                           @NonNull Runnable onProfile,
                           @NonNull Runnable onSettings) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(8));

        GradientDrawable surface = new GradientDrawable();
        surface.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        surface.setCornerRadius(AndroidUtilities.dp(18));
        surface.setStroke(AndroidUtilities.dp(1), 0x22E53945);
        setBackground(surface);
        setElevation(AndroidUtilities.dp(3));
        setClickable(true);
        setFocusable(true);
        setContentDescription(accountDescription(user));
        setOnClickListener(v -> onSettings.run());

        FrameLayout avatarContainer = new FrameLayout(context);
        LayoutParams avatarContainerParams = new LayoutParams(AndroidUtilities.dp(46), AndroidUtilities.dp(46));
        addView(avatarContainer, avatarContainerParams);

        avatar = new BackupImageView(context);
        avatar.setRoundRadius(AndroidUtilities.dp(22));
        AvatarDrawable avatarDrawable = new AvatarDrawable(user);
        avatar.setForUserOrChat(user, avatarDrawable);
        avatarContainer.addView(avatar, new FrameLayout.LayoutParams(
                AndroidUtilities.dp(44), AndroidUtilities.dp(44), Gravity.TOP | Gravity.LEFT));
        avatarContainer.setContentDescription("Open your profile");
        avatarContainer.setClickable(true);
        avatarContainer.setFocusable(true);
        avatarContainer.setOnClickListener(v -> onProfile.run());

        onlineIndicator = new View(context);
        GradientDrawable onlineDot = new GradientDrawable();
        onlineDot.setShape(GradientDrawable.OVAL);
        onlineDot.setColor(isOnline(user) ? 0xFF35B879 : 0xFF858B94);
        onlineDot.setStroke(AndroidUtilities.dp(2), Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        onlineIndicator.setBackground(onlineDot);
        FrameLayout.LayoutParams onlineParams = new FrameLayout.LayoutParams(
                AndroidUtilities.dp(13), AndroidUtilities.dp(13), Gravity.RIGHT | Gravity.BOTTOM);
        avatarContainer.addView(onlineIndicator, onlineParams);

        LinearLayout identity = new LinearLayout(context);
        identity.setOrientation(VERTICAL);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams identityParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        identityParams.leftMargin = AndroidUtilities.dp(11);
        identityParams.rightMargin = AndroidUtilities.dp(8);
        addView(identity, identityParams);
        identity.setContentDescription("Open your profile");
        identity.setClickable(true);
        identity.setFocusable(true);
        identity.setOnClickListener(v -> onProfile.run());

        displayName = new TextView(context);
        displayName.setText(user == null ? "KyloGram user" : UserObject.getUserName(user));
        displayName.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        displayName.setTextSize(15);
        displayName.setTypeface(AndroidUtilities.bold());
        displayName.setSingleLine(true);
        displayName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        identity.addView(displayName, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        username = new TextView(context);
        username.setText(accountSubtitle(user));
        username.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        username.setTextSize(12);
        username.setSingleLine(true);
        username.setEllipsize(android.text.TextUtils.TruncateAt.END);
        identity.addView(username, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        settingsButton = new TextView(context);
        settingsButton.setFocusable(true);
        settingsButton.setClickable(true);
        settingsButton.setGravity(Gravity.CENTER);
        settingsButton.setPadding(0, 0, 0, 0);
        settingsButton.setIncludeFontPadding(false);
        settingsButton.setContentDescription("Open app settings");
        settingsButton.setBackground(makeCircle(accentSurfaceColor()));
        settingsButton.setOnClickListener(v -> onSettings.run());
        updateSettingsIcon();
        addView(settingsButton, new LayoutParams(AndroidUtilities.dp(42), AndroidUtilities.dp(42)));
    }

    public void updateUser(TLRPC.User user) {
        displayName.setText(user == null ? "KyloGram user" : UserObject.getUserName(user));
        username.setText(accountSubtitle(user));
        setContentDescription(accountDescription(user));
        avatar.setForUserOrChat(user, new AvatarDrawable(user));
        GradientDrawable statusDot = new GradientDrawable();
        statusDot.setShape(GradientDrawable.OVAL);
        statusDot.setColor(isOnline(user) ? 0xFF35B879 : 0xFF858B94);
        statusDot.setStroke(AndroidUtilities.dp(2), Theme.getColor(Theme.key_windowBackgroundWhite));
        onlineIndicator.setBackground(statusDot);
    }

    public void updateColors(Theme.ResourcesProvider resourcesProvider) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        surface.setCornerRadius(AndroidUtilities.dp(18));
        surface.setStroke(AndroidUtilities.dp(1), 0x22E53945);
        setBackground(surface);
        displayName.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        username.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        settingsButton.setBackground(makeCircle(accentSurfaceColor()));
        updateSettingsIcon();
    }

    private String accountSubtitle(TLRPC.User user) {
        String handle = user != null && user.username != null && !user.username.isEmpty() ? "@" + user.username : "Personal account";
        return handle + (isOnline(user) ? "  ·  Online" : "  ·  Offline");
    }

    private String accountDescription(TLRPC.User user) {
        String name = user == null ? "KyloGram user" : UserObject.getUserName(user);
        String handle = user != null && user.username != null && !user.username.isEmpty() ? " @" + user.username : "";
        return name + handle + (isOnline(user) ? ", online. Tap for settings; avatar or name for profile." : ", offline. Tap for settings; avatar or name for profile.");
    }

    private boolean isOnline(TLRPC.User user) {
        return user != null && user.status != null
                && user.status.expires > (int) (System.currentTimeMillis() / 1000L);
    }

    private int accentButtonColor() {
        return Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
    }

    private int accentSurfaceColor() {
        return (accentButtonColor() & 0x00FFFFFF) | 0x14000000;
    }

    private int accentStrokeColor() {
        return (accentButtonColor() & 0x00FFFFFF) | 0x22000000;
    }

    private void updateSettingsIcon() {
        Drawable icon = DrawableCompat.wrap(getResources().getDrawable(android.R.drawable.ic_menu_preferences).mutate());
        DrawableCompat.setTint(icon, accentButtonColor());
        icon.setBounds(0, 0, AndroidUtilities.dp(22), AndroidUtilities.dp(22));
        settingsButton.setCompoundDrawables(null, icon, null, null);
    }

    private GradientDrawable makeCircle(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setShape(GradientDrawable.OVAL);
        return drawable;
    }
}
