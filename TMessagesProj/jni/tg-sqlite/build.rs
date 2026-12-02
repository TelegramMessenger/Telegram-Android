fn main() {
    // On Android the final libtmessages.so links the prebuilt libsqlite.a, so nothing is linked here.
    if std::env::var_os("CARGO_FEATURE_HOST_TEST").is_some() {
        println!("cargo:rustc-link-lib=sqlite3");
    }
}
