package org.telegram.messenger;

import android.graphics.Path;
import android.graphics.Paint;

/** Telegyou: статические объекты для пилл-самолёта в списке чатов (не создаются на каждой отрисовке). */
public class TelegyouStreakPill {

    private static final Path PATH = new Path();
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static Path path() {
        return PATH;
    }

    public static Paint paint() {
        return PAINT;
    }
}
