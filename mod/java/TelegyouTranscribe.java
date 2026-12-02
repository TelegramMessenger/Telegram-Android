package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.TranscribeButton;

import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;

/**
 * Telegyou: выбор способа расшифровки голосовых и кружков.
 * «Telegram» — серверная (Premium или пробные попытки).
 * «Telegyou» — бесплатно, на телефоне: встроенный в Telegram распознаватель (модели качает сам Telegram).
 */
public class TelegyouTranscribe {

    public static final int ASK = 0, TELEGRAM = 1, LOCAL = 2;
    private static final HashMap<String, Integer> choice = new HashMap<>();

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou", Context.MODE_PRIVATE);
    }

    public static int mode() {
        return prefs().getInt("asr_mode", ASK);
    }

    public static void setMode(int m) {
        prefs().edit().putInt("asr_mode", m).apply();
    }

    private static String key(MessageObject m) {
        return m.getDialogId() + "_" + m.getId();
    }

    private static boolean media(MessageObject m) {
        return m != null && m.messageOwner != null && (m.isVoice() || m.isRoundVideo());
    }

    /** Есть ли у Telegram модели распознавания (бесплатный способ возможен). */
    public static boolean localAvailable(MessageObject m) {
        try {
            return media(m) && org.telegram.ui.Dictation.DictationAsr.isLocalTranscriptionAvailable(m.currentAccount)
                    && org.telegram.ui.Dictation.DictationAsr.fitsLocalTranscription(m.getDuration());
        } catch (Throwable t) {
            return false;
        }
    }

    /** Мод разрешает функции распознавания речи без Premium (сервер прислал «premium»). */
    public static boolean freeSpeech() {
        return mode() != TELEGRAM;
    }

    /** Выбор для сообщения: TRUE — на телефоне, FALSE — сервер, null — как решит Telegram. */
    public static Boolean forced(MessageObject m) {
        if (!media(m)) {
            return null;
        }
        Integer c = choice.get(key(m));
        int v = c != null ? c : mode();
        if (v == LOCAL) {
            return localAvailable(m);
        }
        if (v == TELEGRAM) {
            return Boolean.FALSE;
        }
        return null;
    }

    /** Показывать кнопку расшифровки без Premium. */
    public static boolean showButton(MessageObject m) {
        return media(m) && mode() != TELEGRAM && localAvailable(m);
    }

    private static boolean premium(MessageObject m) {
        return UserConfig.getInstance(m.currentAccount).isPremium();
    }

    /** Вызывается из TranscribeButton.onTap. true — показали меню, нажатие обработаем после выбора. */
    public static boolean intercept(final TranscribeButton button, final MessageObject m) {
        if (!media(m) || premium(m) || choice.containsKey(key(m)) || mode() != ASK) {
            return false;
        }
        if (!TextUtils.isEmpty(m.messageOwner.voiceTranscription)) {
            return false;
        }
        Context ctx = null;
        try {
            org.telegram.ui.ActionBar.BaseFragment f = org.telegram.ui.LaunchActivity.getSafeLastFragment();
            if (f != null) {
                ctx = f.getParentActivity();
            }
        } catch (Throwable ignored) {
        }
        if (ctx == null) {
            return false;
        }
        showSheet(ctx, m, new Runnable() {
            @Override
            public void run() {
                try {
                    button.onTap();
                } catch (Throwable t) {
                    FileLog.e(t);
                }
            }
        });
        return true;
    }

    private static int dp(float v) {
        return AndroidUtilities.dp(v);
    }

    private static GradientDrawable round(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(r));
        return d;
    }

    private static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(AndroidUtilities.bold());
        }
        return t;
    }

    /** Меню выбора: две большие карточки + «Запомнить выбор». */
    public static void showSheet(Context ctx, final MessageObject m, final Runnable after) {
        final BottomSheet sheet = new BottomSheet(ctx, false);
        final int bg = Theme.getColor(Theme.key_dialogBackground);
        final int fg = Theme.getColor(Theme.key_dialogTextBlack);
        final int gray = Theme.getColor(Theme.key_dialogTextGray3);
        final int accent = TelegyouTheme.accent();
        final boolean dark = ColorUtils.calculateLuminance(bg) < 0.4;
        final int tonal = ColorUtils.blendARGB(bg, accent, dark ? 0.16f : 0.10f);
        final boolean[] remember = {false};
        final boolean localOk = localAvailable(m);

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(14));

        TextView title = text(ctx, TelegyouLang.t("Расшифровка"), 24, fg, true);
        root.addView(title);
        TextView sub = text(ctx, TelegyouLang.t("Как превратить сообщение в текст?"), 15, gray, false);
        sub.setPadding(0, dp(4), 0, dp(14));
        root.addView(sub);

        View.OnClickListener pickTelegram = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choice.put(key(m), TELEGRAM);
                if (remember[0]) {
                    setMode(TELEGRAM);
                }
                sheet.dismiss();
                after.run();
            }
        };
        View.OnClickListener pickLocal = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!localOk) {
                    org.telegram.ui.Components.BulletinFactory.global().createSimpleBulletin(R.raw.error,
                            TelegyouLang.t("Бесплатная расшифровка сейчас недоступна: Telegram не дал модели распознавания для этого аккаунта")).show();
                    return;
                }
                choice.put(key(m), LOCAL);
                if (remember[0]) {
                    setMode(LOCAL);
                }
                sheet.dismiss();
                after.run();
            }
        };

        root.addView(option(ctx, "Telegyou", TelegyouLang.t("Бесплатно"),
                TelegyouLang.t("Прямо на телефоне, без Premium. Звук никуда не отправляется. В первый раз Telegram скачает модель языка."),
                accent, fg, gray, ColorUtils.blendARGB(bg, accent, dark ? 0.28f : 0.18f), true, localOk, pickLocal));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gap.topMargin = dp(8);
        root.addView(option(ctx, "Telegram", "Premium",
                TelegyouLang.t("Официальная расшифровка на серверах Telegram. Нужен Premium или бесплатные попытки недели."),
                accent, fg, gray, tonal, false, true, pickTelegram), gap);

        final TextView rem = text(ctx, "", 15, fg, false);
        rem.setGravity(Gravity.CENTER_VERTICAL);
        rem.setPadding(dp(6), dp(14), dp(6), dp(6));
        final Runnable upd = new Runnable() {
            @Override
            public void run() {
                rem.setText((remember[0] ? "\u2611  " : "\u2610  ") + TelegyouLang.t("Запомнить выбор (изменить можно в настройках мода)"));
            }
        };
        upd.run();
        rem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                remember[0] = !remember[0];
                upd.run();
            }
        });
        root.addView(rem);

        sheet.setCustomView(root);
        sheet.show();
    }

    private static View option(Context c, String name, String badge, String desc, int accent, int fg, int gray,
                               int fill, boolean primary, boolean enabled, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(org.telegram.ui.ActionBar.Theme.createSelectorWithBackgroundDrawable(fill, ColorUtils.setAlphaComponent(accent, 60)));
        card.setClipToOutline(true);
        card.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(primary ? 28 : 20));
            }
        });
        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text(c, name, 19, fg, true));
        TextView b = text(c, badge, 12.5f, primary ? TelegyouTheme.onAccent() : accent, true);
        b.setPadding(dp(10), dp(3), dp(10), dp(4));
        b.setBackground(round(primary ? accent : ColorUtils.setAlphaComponent(accent, 40), 50));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bl.leftMargin = dp(10);
        top.addView(b, bl);
        card.addView(top);
        TextView d = text(c, desc, 14, gray, false);
        d.setPadding(0, dp(6), 0, 0);
        d.setLineSpacing(dp(2), 1f);
        card.addView(d);
        if (!enabled) {
            card.setAlpha(0.55f);
        }
        card.setOnClickListener(click);
        return card;
    }

    // ---------------- звук кружков (mp4) -> 16 кГц моно float ----------------

    public static boolean isMp4(String path) {
        try (FileInputStream in = new FileInputStream(path)) {
            byte[] h = new byte[12];
            if (in.read(h) < 12) {
                return false;
            }
            return h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p';
        } catch (Throwable t) {
            return false;
        }
    }

    public static float[] decodeMp4(String path) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(path);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = f;
                    break;
                }
            }
            if (track < 0) {
                return null;
            }
            ex.selectTrack(track);
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();
            int rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            float[] out = new float[16000 * 30];
            int outLen = 0;
            double pos = 0, step = rate / 16000.0;
            long frame = 0;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            while (!outDone) {
                if (!inDone) {
                    int ii = codec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer buf = codec.getInputBuffer(ii);
                        int n = ex.readSampleData(buf, 0);
                        if (n < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(ii, 0, n, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int oi = codec.dequeueOutputBuffer(info, 10000);
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    step = rate / 16000.0;
                } else if (oi >= 0) {
                    ByteBuffer ob = codec.getOutputBuffer(oi);
                    if (ob != null && info.size > 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        java.nio.ShortBuffer sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int frames = sb.remaining() / Math.max(1, ch);
                        for (int f = 0; f < frames; f++) {
                            float v = 0;
                            for (int k = 0; k < ch; k++) {
                                v += sb.get(f * ch + k);
                            }
                            v = v / ch / 32768f;
                            while (pos <= frame) {
                                if (outLen == out.length) {
                                    if (out.length > 16000 * 60 * 80) {
                                        break;
                                    }
                                    float[] n2 = new float[out.length * 2];
                                    System.arraycopy(out, 0, n2, 0, outLen);
                                    out = n2;
                                }
                                out[outLen++] = v;
                                pos += step;
                            }
                            frame++;
                        }
                    }
                    codec.releaseOutputBuffer(oi, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outDone = true;
                    }
                }
            }
            float[] r = new float[outLen];
            System.arraycopy(out, 0, r, 0, outLen);
            return r;
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        } finally {
            try {
                if (codec != null) {
                    codec.stop();
                    codec.release();
                }
            } catch (Throwable ignored) {
            }
            try {
                ex.release();
            } catch (Throwable ignored) {
            }
        }
    }
}
