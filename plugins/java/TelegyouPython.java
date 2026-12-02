package org.telegram.messenger;

import android.content.Context;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

/**
 * Telegyou + плагины: мост к Python (Chaquopy).
 * Система плагинов - функция exteraGram (exteraSquad), github.com/exteraSquad/exteraGram, GPL-3.0.
 * Класс лежит в модуле приложения и вызывается из TelegyouPlugins через рефлексию.
 */
public class TelegyouPython {

    private static synchronized PyObject module(Context c) {
        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(c.getApplicationContext()));
        }
        return Python.getInstance().getModule("telegyou_plugins");
    }

    public static String loadAll(Context c, String folder, String disabledJson) {
        return module(c).callAttr("load_all", folder, disabledJson).toString();
    }

    public static String engineInfo(Context c) {
        return module(c).callAttr("engine_info").toString();
    }

    public static String logs(Context c) {
        return module(c).callAttr("logs").toString();
    }
}
