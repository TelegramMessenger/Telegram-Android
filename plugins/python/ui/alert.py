# Telegyou: диалоги для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
import android_utils


class AlertDialogBuilder:
    ALERT_TYPE_MESSAGE = 0
    ALERT_TYPE_SPINNER = 1
    ALERT_TYPE_LOADING = 2
    BUTTON_POSITIVE = -1
    BUTTON_NEGATIVE = -2
    BUTTON_NEUTRAL = -3

    def __init__(self, context=None, progress_style=0, resources_provider=None):
        self._title = ""
        self._message = ""
        self._buttons = []
        self._dialog = None

    def set_title(self, title):
        self._title = str(title)
        return self

    def set_message(self, message):
        self._message = str(message)
        return self

    def set_positive_button(self, text, listener=None):
        self._buttons.append(("pos", text, listener))
        return self

    def set_negative_button(self, text, listener=None):
        self._buttons.append(("neg", text, listener))
        return self

    def set_neutral_button(self, text, listener=None):
        self._buttons.append(("neu", text, listener))
        return self

    def create(self):
        return self

    def show(self):
        def run():
            from org.telegram.ui import LaunchActivity
            from org.telegram.ui.ActionBar import AlertDialog
            from java import dynamic_proxy
            act = LaunchActivity.instance
            if act is None:
                return
            b = AlertDialog.Builder(act)
            b.setTitle(self._title)
            b.setMessage(self._message)
            for kind, text, cb in self._buttons:
                class L(dynamic_proxy(AlertDialog.OnButtonClickListener)):
                    def __init__(s, cb=cb):
                        super().__init__()
                        s.cb = cb

                    def onClick(s, d, w):
                        if s.cb:
                            try:
                                s.cb(self, w)
                            except Exception as e:
                                android_utils.log("alert: %s" % e)
                lst = L()
                if kind == "pos":
                    b.setPositiveButton(str(text), lst)
                elif kind == "neg":
                    b.setNegativeButton(str(text), lst)
                else:
                    b.setNeutralButton(str(text), lst)
            self._dialog = b.show()
        android_utils.run_on_ui_thread(run)
        return self

    def dismiss(self):
        if self._dialog is not None:
            android_utils.run_on_ui_thread(lambda: self._dialog.dismiss())
