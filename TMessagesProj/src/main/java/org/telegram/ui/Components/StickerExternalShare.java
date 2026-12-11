package org.telegram.ui.Components;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.ref.WeakReference;

/** Downloads a sticker if necessary, converts it locally and opens Android's share sheet. */
public final class StickerExternalShare implements NotificationCenter.NotificationCenterDelegate {
    private static final int SIZE = 320, FPS = 10, MAX_FRAMES = 30;
    private final WeakReference<Activity> activity;
    private final int account;
    private final TLRPC.Document document;
    private final Object parent;
    private final String fileName;
    private java.util.function.Consumer<File> onConverted;
    private boolean waiting;
    private final Runnable timeout = () -> stopWaiting(true);

    private StickerExternalShare(Activity activity, int account, TLRPC.Document document, Object parent) {
        this.activity = new WeakReference<>(activity);
        this.account = account;
        this.document = document;
        this.parent = parent;
        this.fileName = FileLoader.getAttachFileName(document);
    }

    public static void start(Activity activity, int account, TLRPC.Document document, Object parent) {
        if (activity == null || document == null) return;
        new StickerExternalShare(activity, account, document, parent).begin();
    }

    public static void startBatch(Activity activity, int account, java.util.List<TLRPC.Document> documents, Object parent) {
        if (documents.isEmpty()) return;
        java.util.ArrayList<android.net.Uri> streams = new java.util.ArrayList<>();
        class Batch {
            void next() {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (streams.size() == documents.size()) {
                    Intent intent = new Intent(streams.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
                    intent.setType("image/*");
                    if (streams.size() == 1) intent.putExtra(Intent.EXTRA_STREAM, streams.get(0));
                    else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, streams);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    activity.startActivity(Intent.createChooser(intent, "分享贴纸到其他应用"));
                    return;
                }
                StickerExternalShare job = new StickerExternalShare(activity, account, documents.get(streams.size()), parent);
                job.onConverted = file -> {
                    try {
                        streams.add(FileProvider.getUriForFile(activity, ApplicationLoader.getApplicationId() + ".provider", file));
                        next();
                    } catch (Exception e) { FileLog.e(e); job.toast(R.string.StickerShareFailed); }
                };
                job.begin();
            }
        }
        Toast.makeText(activity, "正在准备 " + documents.size() + " 张贴纸…", Toast.LENGTH_SHORT).show();
        new Batch().next();
    }

    private void begin() {
        FileLoader loader = FileLoader.getInstance(account);
        File path = loader.getPathToAttach(document, true);
        if (path.isFile()) { convert(path); return; }
        waiting = true;
        NotificationCenter.getInstance(account).addObserver(this, NotificationCenter.fileLoaded);
        NotificationCenter.getInstance(account).addObserver(this, NotificationCenter.fileLoadFailed);
        AndroidUtilities.runOnUIThread(timeout, 60000);
        toast(R.string.StickerShareDownloading);
        loader.loadFile(document, parent, FileLoader.PRIORITY_NORMAL, 1);
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (!waiting || args.length == 0 || !fileName.equals(args[0])) return;
        if (id == NotificationCenter.fileLoaded && args.length > 1 && args[1] instanceof File) {
            File path = (File) args[1];
            stopWaiting(false);
            convert(path);
        } else if (id == NotificationCenter.fileLoadFailed) {
            stopWaiting(true);
        }
    }

    private void stopWaiting(boolean error) {
        if (!waiting) return;
        waiting = false;
        AndroidUtilities.cancelRunOnUIThread(timeout);
        NotificationCenter.getInstance(account).removeObserver(this, NotificationCenter.fileLoaded);
        NotificationCenter.getInstance(account).removeObserver(this, NotificationCenter.fileLoadFailed);
        if (error) toast(R.string.StickerShareFailed);
    }

    private void convert(File input) {
        if (onConverted == null) toast(R.string.StickerSharePreparing);
        Utilities.globalQueue.postRunnable(() -> {
            File output = null;
            try {
                boolean animated = MessageObject.isAnimatedStickerDocument(document, true);
                boolean video = MessageObject.isVideoSticker(document);
                File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "sticker_share");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException("Cannot create share cache");
                // Do not delete recent files: the recipient may read the URI after the chooser closes.
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) if (f.lastModified() < System.currentTimeMillis() - 86400000L) f.delete();
                output = File.createTempFile("sticker_", animated || video ? ".gif" : ".png", dir);
                if (animated) convertTgs(input, output);
                else if (video) convertVideo(input, output);
                else convertStatic(input, output);
                final File result = output;
                AndroidUtilities.runOnUIThread(() -> {
                    if (onConverted != null) onConverted.accept(result);
                    else share(result, animated || video);
                });
            } catch (Throwable e) {
                if (output != null) output.delete();
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> toast(R.string.StickerShareFailed));
            }
        });
    }

    private static void convertStatic(File input, File output) throws Exception {
        Bitmap bitmap = BitmapFactory.decodeFile(input.getAbsolutePath());
        if (bitmap == null) throw new IllegalStateException("Invalid static sticker");
        try (FileOutputStream stream = new FileOutputStream(output)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw new IllegalStateException("PNG encoding failed");
        } finally { bitmap.recycle(); }
    }

    private static void convertTgs(File input, File output) throws Exception {
        RLottieNative animation = RLottieNative.createFromFile(input.getAbsolutePath());
        if (animation == null) throw new IllegalStateException("Cannot decode TGS");
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        try (StickerGifEncoder gif = new StickerGifEncoder(new FileOutputStream(output), SIZE, SIZE)) {
            int total = animation.getFrameCount(), rate = animation.getFps();
            if (total <= 0 || rate <= 0) throw new IllegalStateException("Invalid TGS timing");
            int frames = Math.min(MAX_FRAMES, Math.max(1, (int) Math.ceil(total * (double) FPS / rate)));
            int[] pixels = new int[SIZE * SIZE];
            for (int i = 0; i < frames; i++) {
                int frame = Math.min(total - 1, (int) ((long) i * rate / FPS));
                if (animation.getFrame(frame, bitmap, true) < 0) throw new IllegalStateException("Cannot render TGS frame");
                bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
                gif.addFrame(pixels, 100 / FPS);
            }
        } finally { bitmap.recycle(); animation.recycle(); }
    }

    private void convertVideo(File input, File output) throws Exception {
        AnimatedFileDrawable video = new AnimatedFileDrawable(input, true, 0, 0, null, null, null, 0, account, false, null);
        video.setIsWebmSticker(true);
        try (StickerGifEncoder gif = new StickerGifEncoder(new FileOutputStream(output), SIZE, SIZE)) {
            int duration = video.getDurationMs();
            if (duration <= 0) throw new IllegalStateException("Invalid video duration");
            int frames = Math.min(MAX_FRAMES, Math.max(1, (duration + 99) / 100));
            int[] pixels = new int[SIZE * SIZE];
            Bitmap canvasBitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(canvasBitmap);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            try {
            for (int i = 0; i < frames; i++) {
                Bitmap frame = video.getFrameAtTime(i * 100L, true);
                if (frame == null) throw new IllegalStateException("Cannot decode video frame");
                try {
                    canvasBitmap.eraseColor(0);
                    float scale = Math.min((float) SIZE / frame.getWidth(), (float) SIZE / frame.getHeight());
                    float width = frame.getWidth() * scale, height = frame.getHeight() * scale;
                    canvas.drawBitmap(frame, null, new RectF((SIZE - width) / 2, (SIZE - height) / 2, (SIZE + width) / 2, (SIZE + height) / 2), paint);
                    canvasBitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
                    gif.addFrame(pixels, 100 / FPS);
                } finally { frame.recycle(); }
            }
            } finally { canvasBitmap.recycle(); }
        } finally { video.recycle(); }
    }

    private void share(File file, boolean animated) {
        Activity target = activity.get();
        if (target == null || target.isFinishing() || target.isDestroyed()) return;
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(animated ? "image/gif" : "image/png");
            intent.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(target, ApplicationLoader.getApplicationId() + ".provider", file));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            target.startActivity(Intent.createChooser(intent, LocaleController.getString(R.string.StickerShareExternal)));
        } catch (Exception e) { FileLog.e(e); toast(R.string.StickerShareFailed); }
    }

    private void toast(int text) {
        Activity target = activity.get();
        if (target != null && !target.isFinishing() && !target.isDestroyed()) Toast.makeText(target, LocaleController.getString(text), Toast.LENGTH_SHORT).show();
    }
}
