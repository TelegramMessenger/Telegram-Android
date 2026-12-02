# tg-tl

Rust codec for Telegram's TL serialization, the layer under the message cache (`MessagesStorage`) blobs.

* `schema/layer.tl` – constructors of this client's layer (`TLRPC.LAYER`), **generated** from the Java TL
  classes by `tools/extract_tl.py TGNET_DIR schema/layer.tl schema/manual-report.txt`. A constructor is only
  emitted when `readParams()` and `serializeToStream()` of its Java class agree on field types and flag
  conditions. Everything else is an `M` line (listed with the reason in `schema/manual-report.txt`) and decodes to
  `Error::ManualConstructor` rather than to a guess. RPC request classes (write-only) are not decoded.
* `src/` – `Reader`/`Writer` (same wire format as `SerializedData`), `Schema` (registry, schema-driven decode and
  encode) and `Value`.
* `decode_prefix` returns how many bytes were used: cached messages carry a local attach-path trailer after the TL
  body (`writeAttachPath`), which is not TL wire format.

Test: `cargo test --release` (no dependencies). It covers string/bytes padding at every boundary, hand-built
vectors, and an encode/decode/encode round trip of every constructor on random values.

Not verified against Java byte for byte (the Java classes need Android to run): the guarantee is internal
consistency plus the read/write agreement of the Java sources.
