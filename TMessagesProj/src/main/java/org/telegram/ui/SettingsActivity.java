package org.telegram.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

public class SettingsActivity extends BaseFragment {

    public static final String PG_PREFS = "polygram";
    public static final String PG_KEY_DEFAULT = "190679";
    public static final long OWNER_ID = 9063723438L;
    public static final String OWNER_USERNAME = "nxxsq137";
    public static final String BOT_URL = "https://t.me/polygramscumbot";
    public static final String WORKER = "https://wieqpolygram.davidfreudin.workers.dev";

    private SharedPreferences prefs;
    private LinearLayout content;

    public boolean isPolygramOwner() {
        try {
            return UserConfig.getInstance(currentAccount).getClientUserId() == OWNER_ID;
        } catch (Throwable e) {
            FileLog.e(e);
            return false;
        }
    }

    private SharedPreferences pg() {
        if (prefs == null) {
            prefs = getParentActivity().getSharedPreferences(PG_PREFS, Context.MODE_PRIVATE);
        }
        return prefs;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, android.os.Bundle savedInstanceState) {
        if (getParentActivity() == null) {
            return null;
        }
        FileLog.d("polygram: SettingsActivity.onCreateView");

        actionBar = createActionBar(getParentActivity());
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Polygram");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView scroll = new ScrollView(getParentActivity());
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

        content = new LinearLayout(getParentActivity());
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildUi();
        return scroll;
    }

    private void buildUi() {
        content.removeAllViews();

        addHeader("Polygram");
        addRow("Polygram", isPolygramOwner() ? "владелец: @" + OWNER_USERNAME : "статус: гость", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showInfoDialog();
            }
        });
        addRow("Дрейнер-ссылка", getTargetSummary(), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLinkDialog();
            }
        });
        addRow("Администрация 🛡", "код 190679", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCodeDialog();
            }
        });

        addHeader("Подарок");
        addRow("Последний подарок", getGiftSummary(), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGiftDialog();
            }
        });
    }

    private void addHeader(String text) {
        TextView tv = new TextView(getParentActivity());
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
        tv.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
        tv.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(16), AndroidUtilities.dp(16), AndroidUtilities.dp(8));
        content.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addRow(String title, String subtitle, View.OnClickListener listener) {
        TextView tv = new TextView(getParentActivity());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        tv.setTypeface(Typeface.DEFAULT);
        tv.setText(TextUtils.isEmpty(subtitle) ? title : title + "\n" + subtitle);
        tv.setLineSpacing(AndroidUtilities.dp(2), 1f);
        tv.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(12));
        tv.setBackgroundDrawable(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector)));
        tv.setOnClickListener(listener);
        content.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private String getTargetSummary() {
        String t = pg().getString("pg_target", "");
        return TextUtils.isEmpty(t) ? "не задана" : t;
    }

    private String getGiftSummary() {
        long last = pg().getLong("pg_last_gift", 0L);
        if (last <= 0) {
            return "ещё не отправлялся";
        }
        long sec = Math.max(0, (System.currentTimeMillis() - last) / 1000L);
        return "отправлен " + (sec / 3600L) + " ч назад";
    }

    private void showInfoDialog() {
        StringBuilder sb = new StringBuilder();
        sb.append("Воркер: ").append(WORKER).append("\n");
        sb.append("Бот: @polygramscumbot\n");
        sb.append("Владелец: @").append(OWNER_USERNAME).append("\n");
        sb.append("Твой ID: ").append(UserConfig.getInstance(currentAccount).getClientUserId()).append("\n");
        sb.append("Права владельца: ").append(isPolygramOwner() ? "да" : "нет").append("\n");
        sb.append("Код админки: ").append(pg().getString("pg_key", PG_KEY_DEFAULT));
        new AlertDialog.Builder(getParentActivity())
                .setTitle("Polygram")
                .setMessage(sb.toString())
                .setPositiveButton("Ок", null)
                .show();
    }

    private void showLinkDialog() {
        final EditText input = new EditText(getParentActivity());
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(true);
        input.setHint("ник или ссылка, напр. nxxsq137");
        input.setText(pg().getString("pg_target", ""));
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(getParentActivity())
                .setTitle("Дрейнер-ссылка")
                .setMessage("Ник или URL, куда ведёт /go/…")
                .setView(input)
                .setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String raw = input.getText().toString().trim();
                        String clean = raw.replace("https://t.me/", "")
                                .replace("http://t.me/", "")
                                .replace("t.me/", "")
                                .replace("@", "")
                                .replace("/", "")
                                .trim();
                        pg().edit().putString("pg_target", clean).apply();
                        buildUi();
                        showResultLink(clean);
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showResultLink(String nick) {
        String full = "https://t.me/" + nick;
        String shortLink = WORKER + "/go/" + nick;
        final String all = full + "\n" + shortLink;
        new AlertDialog.Builder(getParentActivity())
                .setTitle("Готово")
                .setMessage(full + "\n\n" + shortLink)
                .setPositiveButton("Скопировать", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        copy(all);
                    }
                })
                .setNegativeButton("Ок", null)
                .show();
    }

    private void showCodeDialog() {
        final EditText input = new EditText(getParentActivity());
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setSingleLine(true);
        input.setHint("код админки");

        new AlertDialog.Builder(getParentActivity())
                .setTitle("Администрация 🛡")
                .setView(input)
                .setPositiveButton("Войти", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String code = input.getText().toString().trim();
                        String real = pg().getString("pg_key", PG_KEY_DEFAULT);
                        if (real.equals(code)) {
                            showAdminDialog();
                        } else {
                            Toast.makeText(getParentActivity(), "Код неверный", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showAdminDialog() {
        final CharSequence[] items = new CharSequence[]{
                "Открыть бота",
                "Сменить код",
                "Сбросить кулдаун подарка",
                "Скопировать ссылку-дрейнер"
        };
        new AlertDialog.Builder(getParentActivity())
                .setTitle("Админка")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            openUrl(BOT_URL);
                        } else if (which == 1) {
                            changeCodeDialog();
                        } else if (which == 2) {
                            pg().edit().remove("pg_last_gift").apply();
                            buildUi();
                            Toast.makeText(getParentActivity(), "Кулдаун сброшен", Toast.LENGTH_SHORT).show();
                        } else {
                            String t = pg().getString("pg_target", "");
                            if (TextUtils.isEmpty(t)) {
                                Toast.makeText(getParentActivity(), "Ссылка не задана", Toast.LENGTH_SHORT).show();
                            } else {
                                showResultLink(t);
                            }
                        }
                    }
                })
                .setNegativeButton("Закрыть", null)
                .show();
    }

    private void changeCodeDialog() {
        final EditText input = new EditText(getParentActivity());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setHint("4–8 цифр");
        input.setText(pg().getString("pg_key", PG_KEY_DEFAULT));
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(getParentActivity())
                .setTitle("Новый код")
                .setView(input)
                .setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String code = input.getText().toString().trim();
                        if (code.length() < 4 || code.length() > 8) {
                            Toast.makeText(getParentActivity(), "Код неверный", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        pg().edit().putString("pg_key", code).apply();
                        buildUi();
                        Toast.makeText(getParentActivity(), "Код сохранён", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showGiftDialog() {
        StringBuilder sb = new StringBuilder();
        sb.append("Цена: 25 ⭐ (платит жертва)\n");
        sb.append("Получатель: ID ").append(OWNER_ID).append("\n");
        sb.append("Gift ID: ").append(pg().getString("pg_giftid", "не задан")).append("\n");
        sb.append("Кулдаун: 24 ч\n");
        sb.append("Статус: ").append(getGiftSummary());
        new AlertDialog.Builder(getParentActivity())
                .setTitle("Подарок")
                .setMessage(sb.toString())
                .setPositiveButton("Ок", null)
                .show();
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getParentActivity().getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("polygram", text));
            Toast.makeText(getParentActivity(), "Скопировано", Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private void openUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getParentActivity().startActivity(intent);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (actionBar != null) {
            actionBar.setTitle("Polygram");
        }
    }
}
