package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DegramApi;
import org.telegram.messenger.DegramPremium;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

/** DeGram personal premium: plans and purchase with Telegram Stars or TON (gram). */
public class DegramPremiumActivity extends BaseFragment {

    private LinearLayout list;
    private String pendingCode;
    private boolean polling;
    private int pollCount;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle("DeGram Premium");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(16);
        list.setPadding(pad, pad, pad, pad);
        scroll.addView(list, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        fragmentView = scroll;

        build(context);
        DegramApi.refresh(() -> {
            Context ctx = getParentActivity();
            if (ctx != null && list != null) {
                build(ctx);
            }
        });
        return fragmentView;
    }

    @Override
    public void onFragmentDestroy() {
        polling = false;
        super.onFragmentDestroy();
    }

    private void build(Context context) {
        list.removeAllViews();
        addText(context, "DeGram Premium", 24, true);
        if (DegramPremium.isActive()) {
            addText(context, "Премиум активен: до " + DegramPremium.LIMIT_PREMIUM + " аккаунтов.", 16, false);
        } else {
            addText(context, "Без премиума доступно " + DegramPremium.LIMIT_FREE + " аккаунтов, с премиумом " + DegramPremium.LIMIT_PREMIUM + ".", 16, false);
        }

        JSONArray plans = DegramApi.getPlans();
        if (plans == null || plans.length() == 0) {
            addText(context, "Тарифы пока не загружены. Проверьте соединение.", 15, false);
            return;
        }
        for (int i = 0; i < plans.length(); i++) {
            JSONObject plan = plans.optJSONObject(i);
            if (plan == null) {
                continue;
            }
            final String id = plan.optString("id");
            addText(context, plan.optString("title"), 18, true);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(makeButton(context, "Stars: " + plan.optInt("stars"), () -> buy(id, "stars")), weight());
            row.addView(makeButton(context, "gram (TON): " + plan.optDouble("ton"), () -> buy(id, "gram")), weight());
            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void buy(String planId, String method) {
        long userId = UserConfig.getInstance(currentAccount).getClientUserId();
        DegramApi.createPayment(userId, planId, method, (json, err) -> {
            Context ctx = getParentActivity();
            if (ctx == null) {
                return;
            }
            if (json == null) {
                toast(ctx, "Ошибка: " + err);
                return;
            }
            pendingCode = json.optString("code");
            String url = json.optString("url");
            if ("stars".equals(method)) {
                Browser.openUrl(ctx, url);
            } else {
                AndroidUtilities.addToClipboard(json.optString("comment"));
                toast(ctx, "Переведите " + json.optDouble("amount") + " TON на " + json.optString("wallet")
                        + " с комментарием " + json.optString("comment") + " (комментарий скопирован)");
                try {
                    ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignore) {
                }
            }
            polling = true;
            pollCount = 0;
            AndroidUtilities.runOnUIThread(this::poll, 4000);
        });
    }

    private void poll() {
        if (!polling || pendingCode == null || ++pollCount > 150) {
            polling = false;
            return;
        }
        DegramApi.payStatus(pendingCode, (json, err) -> {
            if (!polling) {
                return;
            }
            String status = json == null ? "" : json.optString("status");
            if ("paid".equals(status)) {
                polling = false;
                DegramApi.refresh(() -> {
                    Context ctx = getParentActivity();
                    if (ctx != null && list != null) {
                        toast(ctx, "Премиум активирован");
                        build(ctx);
                    }
                });
            } else if ("rejected".equals(status) || "expired".equals(status)) {
                polling = false;
            } else {
                AndroidUtilities.runOnUIThread(this::poll, 4000);
            }
        });
    }

    private void toast(Context ctx, String text) {
        Toast.makeText(ctx, text, Toast.LENGTH_LONG).show();
    }

    private void addText(Context context, String text, int sp, boolean bold) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        if (bold) {
            tv.setTypeface(AndroidUtilities.bold());
        }
        tv.setGravity(Gravity.START);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = AndroidUtilities.dp(12);
        list.addView(tv, lp);
    }

    private Button makeButton(Context context, String text, Runnable onClick) {
        Button b = new Button(context);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0xFF7C4DFF);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(AndroidUtilities.dp(4), AndroidUtilities.dp(8), AndroidUtilities.dp(4), 0);
        return lp;
    }
}
