package org.telegram.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.lan.LanClientManager;
import org.telegram.messenger.lan.LanServerManager;
import org.telegram.messenger.lan.LanServerService;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeDescription;

import java.util.ArrayList;
import java.util.List;

public class LanServerActivity extends BaseFragment {
    private LanServerManager server;
    private LinearLayout content;
    private TextView statusText;
    private LinearLayout pendingList;

    @Override
    public boolean onFragmentCreate() {
        server = LanServerManager.getInstance();
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setTitle("LAN server");
        actionBar.setBackButtonImage(org.telegram.messenger.R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);

        ScrollView scrollView = new ScrollView(context);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(24));
        scrollView.addView(content);

        statusText = text(context, "");
        statusText.setTextSize(16);
        statusText.setGravity(Gravity.CENTER);
        content.addView(statusText);

        TextView addressText = text(context, "");
        addressText.setTypeface(Typeface.DEFAULT_BOLD);
        addressText.setTextSize(18);
        addressText.setPadding(0, AndroidUtilities.dp(16), 0, AndroidUtilities.dp(8));
        addressText.setTag("address");
        content.addView(addressText);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(buttons);

        textButton(context, buttons, "Start", v -> startServer());
        textButton(context, buttons, "Stop", v -> stopServer());
        textButton(context, buttons, "Copy URL", v -> AndroidUtilities.addToClipboard(server.getServerUrl()));

        TextView pendingTitle = text(context, "Pending users");
        pendingTitle.setTypeface(Typeface.DEFAULT_BOLD);
        pendingTitle.setPadding(0, AndroidUtilities.dp(24), 0, AndroidUtilities.dp(8));
        content.addView(pendingTitle);

        pendingList = new LinearLayout(context);
        pendingList.setOrientation(LinearLayout.VERTICAL);
        content.addView(pendingList);

        textButton(context, content, "Configure port", v -> showPortDialog());
        textButton(context, content, "Show admin token", v -> {
            AlertDialog.Builder builder = new AlertDialog.Builder(context);
            builder.setTitle("Admin token");
            builder.setMessage(server.getOrCreateAdminToken());
            builder.setPositiveButton("OK", null);
            showDialog(builder.create());
        });
        textButton(context, content, "Join as LAN user", v -> showJoinDialog());
        textButton(context, content, "Open LAN chat", v -> presentFragment(new LanChatActivity()));
        textButton(context, content, "Grant Stars", v -> showGrantStarsDialog());
        textButton(context, content, "Create gift", v -> showCreateGiftDialog());
        textButton(context, content, "Create group", v -> showCreateCommunityDialog("group"));
        textButton(context, content, "Create channel", v -> showCreateCommunityDialog("channel"));

        refresh();
        fragmentView = scrollView;
        return fragmentView;
    }

    private void startServer() {
        try {
            LanServerService.start(getContext());
            refresh();
        } catch (Exception e) {
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
            builder.setTitle("Cannot start LAN server");
            builder.setMessage(e.getMessage());
            builder.setPositiveButton("OK", null);
            showDialog(builder.create());
        }
    }

    private void stopServer() {
        LanServerService.stop(getContext());
        server.stop();
        refresh();
    }

    private void showJoinDialog() {
        Context context = getContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = AndroidUtilities.dp(16);
        layout.setPadding(padding, padding / 2, padding, 0);

        EditText urlEdit = new EditText(context);
        urlEdit.setHint("http://192.168.1.50:8080");
        urlEdit.setText(server.getServerUrl());
        layout.addView(urlEdit);

        EditText nameEdit = new EditText(context);
        nameEdit.setHint("Display name");
        layout.addView(nameEdit);

        EditText passwordEdit = new EditText(context);
        passwordEdit.setHint("Password");
        passwordEdit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(passwordEdit);

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Join LAN server");
        builder.setView(layout);
        builder.setPositiveButton("Register", (dialog, which) -> {
            String url = urlEdit.getText().toString().trim();
            String name = nameEdit.getText().toString().trim();
            String password = passwordEdit.getText().toString();
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    LanClientManager.getInstance().register(url, name, password);
                    AndroidUtilities.runOnUIThread(() -> {
                        AlertDialog.Builder pending = new AlertDialog.Builder(context);
                        pending.setTitle("Request sent");
                        pending.setMessage("Wait for the server creator to accept your registration.");
                        pending.setPositiveButton("OK", null);
                        showDialog(pending.create());
                    });
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> {
                        AlertDialog.Builder error = new AlertDialog.Builder(context);
                        error.setTitle("Registration failed");
                        error.setMessage(e.getMessage());
                        error.setPositiveButton("OK", null);
                        showDialog(error.create());
                    });
                }
            });
        });
        builder.setNeutralButton("Login", (dialog, which) -> {
            String url = urlEdit.getText().toString().trim();
            String name = nameEdit.getText().toString().trim();
            String password = passwordEdit.getText().toString();
            Utilities.globalQueue.postRunnable(() -> {
                try {
                    LanClientManager.getInstance().login(url, name, password);
                    AndroidUtilities.runOnUIThread(() -> presentFragment(new LanChatActivity()));
                } catch (Exception e) {
                    AndroidUtilities.runOnUIThread(() -> {
                        AlertDialog.Builder error = new AlertDialog.Builder(context);
                        error.setTitle("Login unavailable");
                        error.setMessage(e.getMessage());
                        error.setPositiveButton("OK", null);
                        showDialog(error.create());
                    });
                }
            });
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void showGrantStarsDialog() {
        List<LanServerManager.User> users = server.getApprovedUsers();
        if (users.isEmpty()) {
            AlertDialog.Builder error = new AlertDialog.Builder(getContext());
            error.setTitle("No approved users");
            error.setMessage("Approve a user before granting Stars.");
            error.setPositiveButton("OK", null);
            showDialog(error.create());
            return;
        }
        CharSequence[] names = new CharSequence[users.size()];
        for (int i = 0; i < users.size(); i++) {
            names[i] = users.get(i).name + " (" + users.get(i).stars + " Stars)";
        }
        AlertDialog.Builder choose = new AlertDialog.Builder(getContext());
        choose.setTitle("Choose user");
        choose.setItems(names, (dialog, which) -> {
            LanServerManager.User user = users.get(which);
            EditText amount = new EditText(getContext());
            amount.setHint("Amount");
            amount.setInputType(InputType.TYPE_CLASS_NUMBER);
            AlertDialog.Builder grant = new AlertDialog.Builder(getContext());
            grant.setTitle("Grant Stars");
            grant.setView(amount);
            grant.setPositiveButton("Grant", (grantDialog, grantWhich) -> {
                try {
                    long value = Long.parseLong(amount.getText().toString().trim());
                    server.grantStars(user.id, value);
                    AlertDialog.Builder done = new AlertDialog.Builder(getContext());
                    done.setTitle("Stars granted");
                    done.setMessage(value + " Stars -> " + user.name);
                    done.setPositiveButton("OK", null);
                    showDialog(done.create());
                } catch (Exception e) {
                    AlertDialog.Builder invalid = new AlertDialog.Builder(getContext());
                    invalid.setTitle("Invalid grant");
                    invalid.setMessage(e.getMessage());
                    invalid.setPositiveButton("OK", null);
                    showDialog(invalid.create());
                }
            });
            grant.setNegativeButton("Cancel", null);
            showDialog(grant.create());
        });
        choose.setNegativeButton("Cancel", null);
        showDialog(choose.create());
    }

    private void showCreateGiftDialog() {
        Context context = getContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = AndroidUtilities.dp(16);
        layout.setPadding(padding, padding / 2, padding, 0);
        EditText name = new EditText(context);
        name.setHint("Gift name");
        layout.addView(name);
        EditText price = new EditText(context);
        price.setHint("Price in Stars");
        price.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(price);
        EditText emoji = new EditText(context);
        emoji.setHint("Emblem, for example 🎁");
        layout.addView(emoji);
        EditText description = new EditText(context);
        description.setHint("Description");
        layout.addView(description);
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Create LAN gift");
        builder.setView(layout);
        builder.setPositiveButton("Create", (dialog, which) -> {
            try {
                LanServerManager.Gift gift = server.createGift(
                        name.getText().toString(),
                        Long.parseLong(price.getText().toString().trim()),
                        emoji.getText().toString(),
                        description.getText().toString()
                );
                AlertDialog.Builder done = new AlertDialog.Builder(context);
                done.setTitle("Gift created");
                done.setMessage(gift.emoji + " " + gift.name + "\n" + gift.price + " Stars\n" + gift.description);
                done.setPositiveButton("OK", null);
                showDialog(done.create());
            } catch (Exception e) {
                AlertDialog.Builder error = new AlertDialog.Builder(context);
                error.setTitle("Cannot create gift");
                error.setMessage(e.getMessage());
                error.setPositiveButton("OK", null);
                showDialog(error.create());
            }
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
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
        username.setHint("Username, for example local_news");
        layout.addView(username);
        EditText description = new EditText(context);
        description.setHint("Description");
        layout.addView(description);
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(type.equals("channel") ? "Create channel" : "Create group");
        builder.setView(layout);
        builder.setPositiveButton("Create", (dialog, which) -> {
            try {
                LanServerManager.Community community = server.createCommunity(
                        type,
                        title.getText().toString(),
                        username.getText().toString(),
                        description.getText().toString(),
                        null
                );
                AlertDialog.Builder done = new AlertDialog.Builder(context);
                done.setTitle(type.equals("channel") ? "Channel created" : "Group created");
                done.setMessage("@" + community.username + "\n" + community.title);
                done.setPositiveButton("OK", null);
                showDialog(done.create());
            } catch (Exception e) {
                AlertDialog.Builder error = new AlertDialog.Builder(context);
                error.setTitle("Cannot create " + type);
                error.setMessage(e.getMessage());
                error.setPositiveButton("OK", null);
                showDialog(error.create());
            }
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void showPortDialog() {
        Context context = getContext();
        EditText editText = new EditText(context);
        editText.setInputType(InputType.TYPE_CLASS_NUMBER);
        editText.setText(String.valueOf(server.getPort()));
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("LAN server port");
        builder.setView(editText);
        builder.setPositiveButton("Save", (dialog, which) -> {
            try {
                int port = Integer.parseInt(editText.getText().toString().trim());
                if (port < 1 || port > 65535) {
                    throw new IllegalArgumentException();
                }
                if (server.isRunning()) {
                    LanServerService.stop(context);
                    server.stop();
                }
                server.setPort(port);
                LanServerService.start(context);
                refresh();
            } catch (Exception ignore) {
                AlertDialog.Builder error = new AlertDialog.Builder(context);
                error.setTitle("Invalid port");
                error.setMessage("Enter a value from 1 to 65535");
                error.setPositiveButton("OK", null);
                showDialog(error.create());
            }
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void refresh() {
        if (statusText == null) {
            return;
        }
        statusText.setText(server.isRunning() ? "Server is running" : "Server is stopped");
        for (int i = 0; i < content.getChildCount(); i++) {
            View view = content.getChildAt(i);
            if ("address".equals(view.getTag())) {
                ((TextView) view).setText(server.isRunning() ? server.getServerUrl() : "Address: " + server.getLanAddress() + ":" + server.getPort());
            }
        }
        pendingList.removeAllViews();
        List<LanServerManager.User> users = server.getPendingUsers();
        if (users.isEmpty()) {
            pendingList.addView(text(getContext(), "No pending registrations"));
        } else {
            for (LanServerManager.User user : users) {
                LinearLayout row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4));

                TextView name = text(getContext(), user.name);
                name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                row.addView(name);

                textButton(getContext(), row, "Accept", v -> {
                    server.approveUser(user.id);
                    refresh();
                });
                textButton(getContext(), row, "Reject", v -> {
                    server.rejectUser(user.id);
                    refresh();
                });
                pendingList.addView(row);
            }
        }
    }

    private TextView text(Context context, String value) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        return text;
    }

    private void textButton(Context context, LinearLayout parent, String value, View.OnClickListener listener) {
        TextView button = new TextView(context);
        button.setText(value);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText));
        button.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
        button.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 2));
        button.setOnClickListener(listener);
        parent.addView(button);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        return new ArrayList<>();
    }
}
