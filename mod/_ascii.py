# Общие функции для скриптов Telegyou (to_ascii, установка Java-файлов).
def to_ascii(s):
    out = []
    for ch in s:
        o = ord(ch)
        if o < 128:
            out.append(ch)
        elif o < 0x10000:
            out.append("\\u%04x" % o)
        else:
            o -= 0x10000
            out.append("\\u%04x\\u%04x" % (0xD800 + (o >> 10), 0xDC00 + (o & 0x3FF)))
    return "".join(out)

def install(name, dst_dir):
    s = open("mod/java/" + name, encoding="utf-8").read()
    open(dst_dir + name, "w", encoding="ascii").write(to_ascii(s))
    print("  записан", dst_dir + name)
