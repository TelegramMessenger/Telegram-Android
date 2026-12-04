#!/bin/bash
# Plugins build: turn OFF code shrinking (R8). Plugins (exteraGram, exteraSquad) hook Telegram
# classes/methods by name - obfuscation would break them. Debug flags stay off (speed).
F=TMessagesProj_App/build.gradle
python3 - "$F" <<'PY'
import sys,re
p=sys.argv[1]; s=open(p,encoding="utf-8").read()
i=s.find("buildTypes {"); j=s.find("debug {",i)
if i<0 or j<0: print("WARNING: 05-nominify: debug block not found"); sys.exit(0)
k=s.find("}",j); body=s[j:k]
nb=body.replace("minifyEnabled true","minifyEnabled false").replace("shrinkResources true","shrinkResources false")
if nb==body: print("05-nominify: nothing to change")
else: s=s[:j]+nb+s[k:]; open(p,"w",encoding="utf-8").write(s); print("05-nominify: R8 off for plugins build")
PY
