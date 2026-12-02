# Telegyou: часть совместимого слоя для плагинов exteraGram
# (система плагинов - функция exteraGram, exteraSquad, GPL-3.0-or-later).
import traceback

_LOG = []


def log(*args):
    msg = " ".join(str(a) for a in args)
    _LOG.append(msg)
    del _LOG[:-300]
    try:
        from android.util import Log
        Log.i("TelegyouPlugins", msg)
    except Exception:
        print(msg)


def run_on_ui_thread(func, delay=0):
    try:
        from org.telegram.messenger import AndroidUtilities
        from java.lang import Runnable
        from java import dynamic_proxy

        class _R(dynamic_proxy(Runnable)):
            def run(self):
                try:
                    func()
                except Exception:
                    log(traceback.format_exc())

        AndroidUtilities.runOnUIThread(_R(), int(delay))
    except Exception:
        log(traceback.format_exc())


def get_logs():
    return "\n".join(_LOG)
