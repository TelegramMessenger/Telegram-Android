# Telegyou: доступ к клиенту Telegram для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
import android_utils


def _cls(name):
    from java import jclass
    return jclass(name)


def get_account_instance():
    return _cls("org.telegram.messenger.AccountInstance").getInstance(_cls("org.telegram.messenger.UserConfig").selectedAccount)


def get_messages_controller():
    return get_account_instance().getMessagesController()


def get_contacts_controller():
    return get_account_instance().getContactsController()


def get_media_data_controller():
    return get_account_instance().getMediaDataController()


def get_connections_manager():
    return get_account_instance().getConnectionsManager()


def get_user_config():
    return get_account_instance().getUserConfig()


def get_send_messages_helper():
    return get_account_instance().getSendMessagesHelper()


def get_messages_storage():
    return get_account_instance().getMessagesStorage()


def get_file_loader():
    return get_account_instance().getFileLoader()


def get_notification_center():
    return get_account_instance().getNotificationCenter()


def get_last_fragment():
    act = _cls("org.telegram.ui.LaunchActivity").instance
    if act is None:
        return None
    try:
        return act.getActionBarLayout().getLastFragment()
    except Exception:
        return None


def run_on_queue(func, queue_name="pluginsQueue", delay=0):
    import threading
    t = threading.Timer(delay / 1000.0 if delay else 0, func)
    t.daemon = True
    t.start()


def send_text(peer_id, text, replyToMsg=None, replyToTopMsg=None):
    SMH = _cls("org.telegram.messenger.SendMessagesHelper")
    params = SMH.SendMessageParams.of(str(text), int(peer_id))
    send_message(params)


def send_message(params):
    if isinstance(params, dict):
        SMH = _cls("org.telegram.messenger.SendMessagesHelper")
        p = SMH.SendMessageParams.of(str(params.get("message", "")), int(params.get("peer")))
        params = p
    android_utils.run_on_ui_thread(lambda: get_send_messages_helper().sendMessage(params))


def send_request(request, callback=None):
    from java import dynamic_proxy
    RD = _cls("org.telegram.tgnet.RequestDelegate")

    class D(dynamic_proxy(RD)):
        def run(self, response, error):
            if callback:
                try:
                    callback(response, error)
                except Exception as e:
                    android_utils.log("send_request callback: %s" % e)

    return get_connections_manager().sendRequest(request, D())


class RequestCallback:
    def __init__(self, fn):
        self.fn = fn

    def __call__(self, response, error):
        return self.fn(response, error)
