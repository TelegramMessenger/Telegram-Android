# Telegyou: поиск классов и полей для плагинов (совместимо с SDK exteraGram, exteraSquad, GPL-3.0).
# Перехват методов (Xposed) в Telegyou пока не поддерживается.


def find_class(name):
    try:
        from java import jclass
        return jclass(name)
    except Exception:
        return None


def get_private_field(obj, name):
    try:
        f = obj.getClass().getDeclaredField(name)
        f.setAccessible(True)
        return f.get(obj)
    except Exception:
        return None


def set_private_field(obj, name, value):
    try:
        f = obj.getClass().getDeclaredField(name)
        f.setAccessible(True)
        f.set(obj, value)
        return True
    except Exception:
        return False


def get_static_private_field(clazz, name):
    try:
        f = clazz.getClass().getDeclaredField(name) if not hasattr(clazz, "getDeclaredField") else clazz.getDeclaredField(name)
        f.setAccessible(True)
        return f.get(None)
    except Exception:
        return None
