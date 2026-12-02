# tg-sqlite tests

JVM integration test: loads the real `libtg_sqlite.so` into a JVM through the same JNI symbols Android uses.

    cd TMessagesProj/jni/tg-sqlite
    ./tests/run.sh

Needs a JDK and the system `libsqlite3` (`host-test` feature). `java/org/telegram/SQLite/*.java` only declare the
native methods of the production classes; keep their signatures in sync with `src/main/java/org/telegram/SQLite`.
