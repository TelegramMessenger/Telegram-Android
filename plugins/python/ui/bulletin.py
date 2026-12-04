# Telegyou: всплывающие подсказки для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
import android_utils


def _toast(text):
    def run():
        from android.widget import Toast
        from org.telegram.messenger import ApplicationLoader
        Toast.makeText(ApplicationLoader.applicationContext, str(text), Toast.LENGTH_SHORT).show()
    android_utils.run_on_ui_thread(run)


class BulletinHelper:
    @staticmethod
    def show_info(text, fragment=None):
        _toast(text)

    @staticmethod
    def show_success(text, fragment=None):
        _toast(text)

    @staticmethod
    def show_error(text, fragment=None):
        _toast(text)

    @staticmethod
    def show_simple(text, icon_res_id=0, fragment=None):
        _toast(text)

    @staticmethod
    def show_copied_to_clipboard(text=None, fragment=None):
        _toast(text or "Copied")
