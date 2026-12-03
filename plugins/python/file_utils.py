# Telegyou: работа с файлами для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
import os


def _ctx():
    from java import jclass
    return jclass("org.telegram.messenger.ApplicationLoader").applicationContext


def get_plugins_dir():
    return os.path.join(str(_ctx().getFilesDir().getAbsolutePath()), "plugins")


def get_cache_dir():
    return str(_ctx().getCacheDir().getAbsolutePath())


def get_files_dir():
    return str(_ctx().getFilesDir().getAbsolutePath())


def ensure_dir_exists(path):
    os.makedirs(path, exist_ok=True)
    return path


def read_file(path, mode="r"):
    with open(path, mode) as f:
        return f.read()


def write_file(path, data, mode="w"):
    ensure_dir_exists(os.path.dirname(path) or ".")
    with open(path, mode) as f:
        f.write(data)


def delete_file(path):
    try:
        os.remove(path)
        return True
    except OSError:
        return False


def list_dir(path):
    return os.listdir(path) if os.path.isdir(path) else []
