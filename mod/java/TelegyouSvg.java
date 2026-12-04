package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.Xml;

import androidx.core.graphics.PathParser;

import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;

/** Telegyou: простая отрисовка SVG для значков (path, circle, ellipse, rect, polygon, g с transform). */
public class TelegyouSvg {

    public static Bitmap render(File f, int size) {
        try (InputStream in = new FileInputStream(f)) {
            return render(in, size);
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        }
    }

    private static float num(String v, float def) {
        if (v == null) {
            return def;
        }
        v = v.trim().replaceAll("[a-zA-Z%]+$", "");
        try {
            return Float.parseFloat(v);
        } catch (Throwable t) {
            return def;
        }
    }

    private static Integer color(String v) {
        if (v == null) {
            return null;
        }
        v = v.trim();
        if (v.equals("none") || v.equals("transparent")) {
            return 0;
        }
        try {
            if (v.startsWith("#") && v.length() == 4) {
                v = "#" + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2) + v.charAt(3) + v.charAt(3);
            }
            if (v.startsWith("rgb(")) {
                String[] p = v.substring(4, v.length() - 1).split(",");
                return Color.rgb((int) num(p[0], 0), (int) num(p[1], 0), (int) num(p[2], 0));
            }
            return Color.parseColor(v);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String styleValue(String style, String key) {
        if (style == null) {
            return null;
        }
        for (String part : style.split(";")) {
            int i = part.indexOf(':');
            if (i > 0 && part.substring(0, i).trim().equals(key)) {
                return part.substring(i + 1).trim();
            }
        }
        return null;
    }

    private static String attr(XmlPullParser p, String name) {
        String v = styleValue(p.getAttributeValue(null, "style"), name);
        return v != null ? v : p.getAttributeValue(null, name);
    }

    private static Matrix transform(String t) {
        Matrix m = new Matrix();
        if (t == null) {
            return m;
        }
        java.util.regex.Matcher mt = java.util.regex.Pattern.compile("(\\w+)\\s*\\(([^)]*)\\)").matcher(t);
        while (mt.find()) {
            String[] a = mt.group(2).trim().split("[\\s,]+");
            float[] v = new float[a.length];
            for (int i = 0; i < a.length; i++) {
                v[i] = num(a[i], 0);
            }
            Matrix x = new Matrix();
            switch (mt.group(1)) {
                case "translate":
                    x.setTranslate(v[0], v.length > 1 ? v[1] : 0);
                    break;
                case "scale":
                    x.setScale(v[0], v.length > 1 ? v[1] : v[0]);
                    break;
                case "rotate":
                    if (v.length >= 3) {
                        x.setRotate(v[0], v[1], v[2]);
                    } else {
                        x.setRotate(v[0]);
                    }
                    break;
                case "matrix":
                    if (v.length == 6) {
                        x.setValues(new float[]{v[0], v[2], v[4], v[1], v[3], v[5], 0, 0, 1});
                    }
                    break;
                default:
                    break;
            }
            m.preConcat(x);
        }
        return m;
    }

    private static class State {
        Matrix matrix = new Matrix();
        Integer fill = Color.BLACK;
        float opacity = 1f;
    }

    public static Bitmap render(InputStream in, int size) throws Exception {
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(in, null);
        Bitmap bmp = null;
        Canvas canvas = null;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        ArrayList<State> stack = new ArrayList<>();
        State cur = new State();
        int ev;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.END_TAG) {
                String n = p.getName();
                if (("g".equals(n) || "svg".equals(n)) && !stack.isEmpty()) {
                    cur = stack.remove(stack.size() - 1);
                }
                continue;
            }
            if (ev != XmlPullParser.START_TAG) {
                continue;
            }
            String n = p.getName();
            if ("svg".equals(n)) {
                float vx = 0, vy = 0, vw = num(p.getAttributeValue(null, "width"), size), vh = num(p.getAttributeValue(null, "height"), size);
                String vb = p.getAttributeValue(null, "viewBox");
                if (vb != null) {
                    String[] a = vb.trim().split("[\\s,]+");
                    if (a.length == 4) {
                        vx = num(a[0], 0);
                        vy = num(a[1], 0);
                        vw = num(a[2], vw);
                        vh = num(a[3], vh);
                    }
                }
                bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                canvas = new Canvas(bmp);
                stack.add(cur);
                State s = new State();
                float k = Math.min(size / vw, size / vh);
                s.matrix.setTranslate(-vx, -vy);
                s.matrix.postScale(k, k);
                s.matrix.postTranslate((size - vw * k) / 2f, (size - vh * k) / 2f);
                cur = s;
                continue;
            }
            if (canvas == null || "defs".equals(n) || "clipPath".equals(n) || "mask".equals(n)) {
                if ("defs".equals(n) || "clipPath".equals(n) || "mask".equals(n)) {
                    skip(p);
                }
                continue;
            }
            State s = new State();
            s.matrix.set(cur.matrix);
            s.matrix.preConcat(transform(p.getAttributeValue(null, "transform")));
            Integer fc = color(attr(p, "fill"));
            s.fill = fc != null ? fc : cur.fill;
            s.opacity = cur.opacity * num(attr(p, "opacity"), 1f);
            if ("g".equals(n)) {
                stack.add(cur);
                cur = s;
                continue;
            }
            Path path = null;
            try {
                switch (n) {
                    case "path": {
                        String d = p.getAttributeValue(null, "d");
                        if (d != null) {
                            path = PathParser.createPathFromPathData(d.trim());
                            if ("evenodd".equals(attr(p, "fill-rule"))) {
                                path.setFillType(Path.FillType.EVEN_ODD);
                            }
                        }
                        break;
                    }
                    case "circle": {
                        path = new Path();
                        path.addCircle(num(p.getAttributeValue(null, "cx"), 0), num(p.getAttributeValue(null, "cy"), 0), num(p.getAttributeValue(null, "r"), 0), Path.Direction.CW);
                        break;
                    }
                    case "ellipse": {
                        float cx = num(p.getAttributeValue(null, "cx"), 0), cy = num(p.getAttributeValue(null, "cy"), 0);
                        float rx = num(p.getAttributeValue(null, "rx"), 0), ry = num(p.getAttributeValue(null, "ry"), 0);
                        path = new Path();
                        path.addOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW);
                        break;
                    }
                    case "rect": {
                        float x = num(p.getAttributeValue(null, "x"), 0), y = num(p.getAttributeValue(null, "y"), 0);
                        float w = num(p.getAttributeValue(null, "width"), 0), h = num(p.getAttributeValue(null, "height"), 0);
                        float rx = num(p.getAttributeValue(null, "rx"), 0), ry = num(p.getAttributeValue(null, "ry"), rx);
                        path = new Path();
                        path.addRoundRect(new RectF(x, y, x + w, y + h), rx, ry, Path.Direction.CW);
                        break;
                    }
                    case "polygon": {
                        String pts = p.getAttributeValue(null, "points");
                        if (pts != null) {
                            String[] a = pts.trim().split("[\\s,]+");
                            path = new Path();
                            for (int i = 0; i + 1 < a.length; i += 2) {
                                if (i == 0) {
                                    path.moveTo(num(a[i], 0), num(a[i + 1], 0));
                                } else {
                                    path.lineTo(num(a[i], 0), num(a[i + 1], 0));
                                }
                            }
                            path.close();
                        }
                        break;
                    }
                    default:
                        break;
                }
            } catch (Throwable t) {
                path = null;
            }
            if (path != null && s.fill != null && s.fill != 0) {
                float fo = num(attr(p, "fill-opacity"), 1f);
                path.transform(s.matrix);
                paint.setColor(s.fill);
                paint.setAlpha(Math.max(0, Math.min(255, (int) (Color.alpha(s.fill) * s.opacity * fo))));
                canvas.drawPath(path, paint);
            }
        }
        return bmp;
    }

    private static void skip(XmlPullParser p) throws Exception {
        int depth = 1;
        while (depth > 0) {
            int ev = p.next();
            if (ev == XmlPullParser.START_TAG) {
                depth++;
            } else if (ev == XmlPullParser.END_TAG) {
                depth--;
            } else if (ev == XmlPullParser.END_DOCUMENT) {
                return;
            }
        }
    }
}
