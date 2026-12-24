package org.telegram.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.TLRPC;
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

    public KyloGramUserBar(@NonNull Context context,
                           Theme.ResourcesProvider resourcesProvider,
                           TLRPC.User user,
                           @NonNull Runnable onProfile,
                           @NonNull Runnable onSettings) {
        super(context);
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
        setContentDescription("KyloGram account controls. Tap for settings; tap your avatar or name for your profile.");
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

        TextView settings = new TextView(context);
        settings.setText("⚙");
        settings.setFocusable(true);
        settings.setClickable(true);
        settings.setTextSize(22);
        settings.setTextColor(0xFFE53945);
        settings.setGravity(Gravity.CENTER);
        settings.setContentDescription("Open app settings");
        settings.setBackground(makeCircle(0x14E53945));
        settings.setOnClickListener(v -> onSettings.run());
        addView(settings, new LayoutParams(AndroidUtilities.dp(42), AndroidUtilities.dp(42)));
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

    private GradientDrawable makeCircle(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setShape(GradientDrawable.OVAL);
        return drawable;
    }
}
