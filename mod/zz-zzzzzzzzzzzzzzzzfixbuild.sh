#!/bin/bash
# Fix: AlertDialog.Builder buttons need OnButtonClickListener
python3 - <<'PY'
import re, glob

files = glob.glob("**/TelegyouProxyFragment.java", recursive=True)
if not files:
    print("WARNING fixbuild: TelegyouProxyFragment.java not found")
else:
    path = files[0]
    src = open(path, encoding="utf-8").read()
    pattern = re.compile(
        r'new\s+android\.content\.DialogInterface\.OnClickListener\(\)\s*\{(\s*@Override)?(\s*)public\s+void\s+onClick\(\s*(?:android\.content\.)?DialogInterface\s+(\w+)\s*,\s*int\s+(\w+)\s*\)'
    )
    def repl(m):
        return ('new org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener() {'
                + (m.group(1) or '') + m.group(2)
                + 'public void onClick(org.telegram.ui.ActionBar.AlertDialog '
                + m.group(3) + ', int ' + m.group(4) + ')')
    new, n = pattern.subn(repl, src)
    if n == 0:
        print("WARNING fixbuild: nothing to replace (already fixed or other form)")
    else:
        open(path, "w", encoding="utf-8").write(new)
        print("fixbuild: replaced", n, "listeners in", path)
PY
