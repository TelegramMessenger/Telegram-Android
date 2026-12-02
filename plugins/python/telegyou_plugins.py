# Telegyou: загрузчик плагинов.
# Система плагинов и формат .plugin - функция exteraGram (exteraSquad),
# https://github.com/exteraSquad/exteraGram (GPL-3.0-or-later).
import ast
import json
import os
import sys
import traceback
import types

import android_utils
import base_plugin

_loaded = {}  # id -> (module, instance)
META_KEYS = ("__id__", "__name__", "__description__", "__author__", "__version__",
             "__icon__", "__min_version__")


def _read_meta(path):
    """Читает метаданные без запуска кода (как в exteraGram: __id__, __name__ ...)."""
    meta = {}
    with open(path, encoding="utf-8") as f:
        tree = ast.parse(f.read(), path)
    for node in tree.body:
        if isinstance(node, ast.Assign) and len(node.targets) == 1 \
                and isinstance(node.targets[0], ast.Name) and node.targets[0].id in META_KEYS:
            try:
                meta[node.targets[0].id.strip("_")] = ast.literal_eval(node.value)
            except Exception:
                pass
    return meta


def _find_plugin_class(module):
    for value in vars(module).values():
        if isinstance(value, type) and issubclass(value, base_plugin.BasePlugin) \
                and value is not base_plugin.BasePlugin:
            return value
    return None


def _unload(pid):
    item = _loaded.pop(pid, None)
    if not item:
        return
    module, inst = item
    try:
        inst.on_plugin_unload()
    except Exception:
        android_utils.log(traceback.format_exc())
    for c in getattr(inst, "_cleanups", []):
        try:
            c()
        except Exception:
            pass
    sys.modules.pop("telegyou_plugin_" + pid, None)


def _load(path, meta):
    pid = str(meta.get("id"))
    with open(path, encoding="utf-8") as f:
        code = compile(f.read(), path, "exec")
    module = types.ModuleType("telegyou_plugin_" + pid)
    module.__file__ = path
    sys.modules[module.__name__] = module
    exec(code, module.__dict__)
    cls = _find_plugin_class(module)
    if cls is None:
        raise RuntimeError("no BasePlugin subclass in plugin")
    inst = cls()
    inst.id = pid
    inst.name = str(meta.get("name", pid))
    inst.on_plugin_load()
    _loaded[pid] = (module, inst)


def load_all(folder, disabled_json="[]"):
    """Загружает все включённые плагины из папки. Возвращает JSON со списком."""
    disabled = set(json.loads(disabled_json or "[]"))
    for pid in list(_loaded):
        _unload(pid)
    result = []
    if not os.path.isdir(folder):
        os.makedirs(folder, exist_ok=True)
    for name in sorted(os.listdir(folder)):
        if not (name.endswith(".py") or name.endswith(".plugin")):
            continue
        path = os.path.join(folder, name)
        info = {"file": name, "id": name.rsplit(".", 1)[0], "name": name, "author": "",
                "version": "", "description": "", "enabled": False, "error": ""}
        try:
            meta = _read_meta(path)
            if not meta.get("id"):
                meta["id"] = info["id"]
            info.update({k: str(meta.get(k, info.get(k, ""))) for k in
                         ("id", "name", "author", "version", "description")})
            if info["id"] in disabled:
                info["error"] = ""
            else:
                _load(path, meta)
                info["enabled"] = True
        except Exception as e:
            info["error"] = "%s: %s" % (type(e).__name__, e)
            android_utils.log(traceback.format_exc())
        result.append(info)
    return json.dumps(result, ensure_ascii=False)


def engine_info():
    return "Python %s" % sys.version.split()[0]


def logs():
    return android_utils.get_logs()
