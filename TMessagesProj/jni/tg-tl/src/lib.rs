//! Schema-driven TL codec.
//!
//! The wire format is the one of `org.telegram.tgnet.SerializedData`: little endian integers,
//! length-prefixed strings padded to 4 bytes, boxed objects led by a 32-bit constructor id, vectors
//! led by `0x1cb5c415`. The constructors and their fields come from `schema/layer.tl`, which
//! `tools/extract_tl.py` derives from the Java TL classes (so it is the schema of *this* client).

pub mod reader;
pub mod schema;
pub mod value;
pub mod writer;

pub use schema::{Constructor, FieldType, Schema};
pub use value::{Object, Value};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Error {
    /// Input ended while `needed` more bytes were required at `offset`.
    Eof { offset: usize, needed: usize },
    UnknownConstructor { offset: usize, id: u32 },
    /// The constructor exists in the Java sources but could not be extracted with certainty.
    ManualConstructor { offset: usize, id: u32, name: String },
    BadBool { offset: usize, id: u32 },
    BadVector { offset: usize, id: u32 },
    BadLength { offset: usize, len: usize },
    TooDeep { offset: usize },
    /// `encode`: the value does not fit the schema (message says how).
    Invalid(String),
}

impl std::fmt::Display for Error {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        write!(f, "{self:?}")
    }
}
impl std::error::Error for Error {}

pub type Result<T> = std::result::Result<T, Error>;

/// Decodes one boxed object from the start of `data`; returns it with the number of bytes used.
/// Trailing bytes are left to the caller (the message cache appends a local attach path to messages).
pub fn decode_prefix(schema: &Schema, data: &[u8]) -> Result<(Value, usize)> {
    let mut r = reader::Reader::new(data);
    let v = schema.read_boxed(&mut r, 0)?;
    Ok((v, r.position()))
}

/// Encodes a boxed object.
pub fn encode(schema: &Schema, value: &Value) -> Result<Vec<u8>> {
    let mut w = writer::Writer::new();
    schema.write_boxed(&mut w, value)?;
    Ok(w.into_inner())
}
