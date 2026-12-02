//! The constructor registry, parsed from `schema/layer.tl`, and the schema-driven reader/writer.

use crate::reader::Reader;
use crate::value::{Object, Value};
use crate::writer::Writer;
use crate::{Error, Result};
use std::collections::HashMap;

pub const VECTOR_ID: u32 = 0x1cb5c415;
pub const BOOL_TRUE: u32 = 0x997275b5;
pub const BOOL_FALSE: u32 = 0xbc799737;
const MAX_DEPTH: usize = 64;

const LAYER_TL: &str = include_str!("../schema/layer.tl");

#[derive(Debug, Clone, PartialEq)]
pub enum FieldType {
    /// A flags word (`flags`, `flags2`): the presence bits of the conditional fields that name it.
    Flags,
    /// A boolean carried by a flag bit alone (`flag(flags.3)`); no bytes of its own.
    FlagBit,
    Int,
    Long,
    Double,
    String,
    Bytes,
    /// Boxed bool: constructor `boolTrue`/`boolFalse`.
    Bool,
    /// Boxed object of the named type (constructor id read from the stream).
    Object(String),
    /// Boxed vector.
    Vector(Box<FieldType>),
}

#[derive(Debug, Clone)]
pub struct Field {
    pub name: String,
    /// `(flags field name, bit)` when the field is only present if that bit is set.
    pub cond: Option<(String, u32)>,
    pub ty: FieldType,
    /// For `FlagBit`: the bit that carries the value.
    pub bit: Option<(String, u32)>,
}

#[derive(Debug, Clone)]
pub struct Constructor {
    pub id: u32,
    pub name: String,
    /// The boxed type this constructor belongs to (Java superclass), e.g. `TLRPC.Message`.
    pub ty: String,
    pub fields: Vec<Field>,
}

pub struct Schema {
    by_id: HashMap<u32, Constructor>,
    manual: HashMap<u32, String>,
    by_type: HashMap<String, Vec<u32>>,
}

fn parse_type(s: &str) -> std::result::Result<FieldType, String> {
    Ok(match s {
        "#" => FieldType::Flags,
        "int" => FieldType::Int,
        "long" => FieldType::Long,
        "double" => FieldType::Double,
        "string" => FieldType::String,
        "bytes" => FieldType::Bytes,
        "bool" => FieldType::Bool,
        _ => {
            if let Some(inner) = s.strip_prefix("obj(").and_then(|x| x.strip_suffix(')')) {
                FieldType::Object(inner.to_string())
            } else if let Some(inner) = s.strip_prefix("vec(").and_then(|x| x.strip_suffix(')')) {
                FieldType::Vector(Box::new(parse_type(inner)?))
            } else {
                return Err(format!("unknown type {s}"));
            }
        }
    })
}

fn parse_cond(s: &str) -> std::result::Result<(String, u32), String> {
    let (name, bit) = s.rsplit_once('.').ok_or_else(|| format!("bad condition {s}"))?;
    Ok((name.to_string(), bit.parse().map_err(|_| format!("bad bit in {s}"))?))
}

fn parse_field(tok: &str) -> std::result::Result<Field, String> {
    let (name, rest) = tok.split_once(':').ok_or_else(|| format!("bad field {tok}"))?;
    if let Some(inner) = rest.strip_prefix("flag(").and_then(|x| x.strip_suffix(')')) {
        return Ok(Field { name: name.into(), cond: None, ty: FieldType::FlagBit, bit: Some(parse_cond(inner)?) });
    }
    // `flags.3?type` -- the type may itself contain '?'-free text only, so split at the first '?'
    if let Some((cond, ty)) = rest.split_once('?') {
        return Ok(Field { name: name.into(), cond: Some(parse_cond(cond)?), ty: parse_type(ty)?, bit: None });
    }
    Ok(Field { name: name.into(), cond: None, ty: parse_type(rest)?, bit: None })
}

impl Schema {
    /// The schema of this client's TL layer, embedded at build time.
    pub fn layer() -> Schema {
        Schema::parse(LAYER_TL).expect("schema/layer.tl is generated and well formed")
    }

    pub fn parse(text: &str) -> std::result::Result<Schema, String> {
        let mut by_id = HashMap::new();
        let mut manual = HashMap::new();
        for (n, line) in text.lines().enumerate() {
            let mut it = line.split_whitespace();
            let Some(kind) = it.next() else { continue };
            if kind.starts_with('#') {
                continue;
            }
            let id_s = it.next().ok_or_else(|| format!("line {}: missing id", n + 1))?;
            let id = u32::from_str_radix(id_s, 16).map_err(|e| format!("line {}: {e}", n + 1))?;
            let name = it.next().ok_or_else(|| format!("line {}: missing name", n + 1))?.to_string();
            match kind {
                "C" => {
                    let ty = it.next().ok_or_else(|| format!("line {}: missing type", n + 1))?.to_string();
                    let fields = it.map(parse_field).collect::<std::result::Result<Vec<_>, _>>()
                        .map_err(|e| format!("line {}: {e}", n + 1))?;
                    if by_id.insert(id, Constructor { id, name, ty, fields }).is_some() {
                        return Err(format!("line {}: duplicate constructor {id:08x}", n + 1));
                    }
                }
                "M" => {
                    manual.insert(id, name);
                }
                "A" | "X" => {}
                other => return Err(format!("line {}: unknown record {other}", n + 1)),
            }
        }
        let mut by_type: HashMap<String, Vec<u32>> = HashMap::new();
        for c in by_id.values() {
            by_type.entry(c.ty.clone()).or_default().push(c.id);
            by_type.entry(c.name.clone()).or_default().push(c.id); // a concrete class used as a type
        }
        for v in by_type.values_mut() {
            v.sort_unstable();
            v.dedup();
        }
        Ok(Schema { by_id, manual, by_type })
    }

    pub fn constructor(&self, id: u32) -> Option<&Constructor> {
        self.by_id.get(&id)
    }
    pub fn constructors(&self) -> impl Iterator<Item = &Constructor> {
        self.by_id.values()
    }
    pub fn manual_constructors(&self) -> impl Iterator<Item = (&u32, &String)> {
        self.manual.iter()
    }
    /// Constructor ids of a boxed type name such as `TLRPC.Peer`.
    pub fn type_constructors(&self, ty: &str) -> &[u32] {
        self.by_type.get(ty).map(|v| v.as_slice()).unwrap_or(&[])
    }

    // ------------------------------------------------------------------ reading

    pub(crate) fn read_boxed(&self, r: &mut Reader, depth: usize) -> Result<Value> {
        if depth > MAX_DEPTH {
            return Err(Error::TooDeep { offset: r.position() });
        }
        let at = r.position();
        let id = r.u32()?;
        self.read_object_body(r, id, at, depth)
    }

    fn read_object_body(&self, r: &mut Reader, id: u32, at: usize, depth: usize) -> Result<Value> {
        let Some(c) = self.by_id.get(&id) else {
            return Err(match self.manual.get(&id) {
                Some(name) => Error::ManualConstructor { offset: at, id, name: name.clone() },
                None => Error::UnknownConstructor { offset: at, id },
            });
        };
        let mut words: HashMap<&str, u32> = HashMap::new();
        let mut fields = Vec::with_capacity(c.fields.len());
        for f in &c.fields {
            match f.ty {
                FieldType::Flags => {
                    let w = r.u32()?;
                    words.insert(f.name.as_str(), w);
                    fields.push((f.name.clone(), Value::Int(w as i32)));
                }
                FieldType::FlagBit => {
                    let (w, bit) = f.bit.as_ref().unwrap();
                    let set = words.get(w.as_str()).map_or(false, |x| x >> bit & 1 == 1);
                    fields.push((f.name.clone(), Value::Bool(set)));
                }
                _ => {
                    if let Some((w, bit)) = &f.cond {
                        if !words.get(w.as_str()).map_or(false, |x| x >> bit & 1 == 1) {
                            continue;
                        }
                    }
                    fields.push((f.name.clone(), self.read_value(r, &f.ty, depth)?));
                }
            }
        }
        Ok(Value::Object(Box::new(Object { id, name: c.name.clone(), fields })))
    }

    fn read_value(&self, r: &mut Reader, ty: &FieldType, depth: usize) -> Result<Value> {
        Ok(match ty {
            FieldType::Int => Value::Int(r.i32()?),
            FieldType::Long => Value::Long(r.i64()?),
            FieldType::Double => Value::Double(r.f64()?),
            FieldType::String => Value::String(r.string()?),
            FieldType::Bytes => Value::Bytes(r.bytes()?),
            FieldType::Bool => {
                let at = r.position();
                match r.u32()? {
                    BOOL_TRUE => Value::Bool(true),
                    BOOL_FALSE => Value::Bool(false),
                    id => return Err(Error::BadBool { offset: at, id }),
                }
            }
            FieldType::Object(_) => self.read_boxed(r, depth + 1)?,
            FieldType::Vector(inner) => {
                let at = r.position();
                let magic = r.u32()?;
                if magic != VECTOR_ID {
                    return Err(Error::BadVector { offset: at, id: magic });
                }
                let n = r.i32()?;
                // every element takes at least 4 bytes (Vector.validateSize in Java)
                if n < 0 || (n as usize).checked_mul(4).map_or(true, |b| b > r.remaining()) {
                    return Err(Error::BadVector { offset: at, id: n as u32 });
                }
                let mut items = Vec::with_capacity(n as usize);
                for _ in 0..n {
                    items.push(self.read_value(r, inner, depth)?);
                }
                Value::Vector(items)
            }
            FieldType::Flags | FieldType::FlagBit => unreachable!("handled in read_object_body"),
        })
    }

    // ------------------------------------------------------------------ writing

    pub(crate) fn write_boxed(&self, w: &mut Writer, v: &Value) -> Result<()> {
        let Value::Object(o) = v else {
            return Err(Error::Invalid("expected an object".into()));
        };
        let c = self.by_id.get(&o.id).ok_or(Error::UnknownConstructor { offset: 0, id: o.id })?;
        w.u32(o.id);
        // Flags words: start from the stored word (keeps bits the schema does not know), then set or
        // clear the bit of every conditional field by presence.
        let mut words: HashMap<&str, u32> = HashMap::new();
        for f in &c.fields {
            if f.ty == FieldType::Flags {
                let base = match o.get(&f.name) {
                    Some(Value::Int(x)) => *x as u32,
                    _ => 0,
                };
                words.insert(f.name.as_str(), base);
            }
        }
        for f in &c.fields {
            if let Some((word, bit)) = &f.cond {
                let w_ = words.get_mut(word.as_str()).ok_or_else(|| Error::Invalid(format!("no flags word {word}")))?;
                if o.get(&f.name).is_some() { *w_ |= 1 << bit } else { *w_ &= !(1 << bit) }
            }
            if f.ty == FieldType::FlagBit {
                let (word, bit) = f.bit.as_ref().unwrap();
                let w_ = words.get_mut(word.as_str()).ok_or_else(|| Error::Invalid(format!("no flags word {word}")))?;
                match o.get(&f.name) {
                    Some(Value::Bool(true)) => *w_ |= 1 << bit,
                    _ => *w_ &= !(1 << bit),
                }
            }
        }
        for f in &c.fields {
            match f.ty {
                FieldType::Flags => w.u32(words[f.name.as_str()]),
                FieldType::FlagBit => {}
                _ => {
                    let val = o.get(&f.name);
                    if f.cond.is_some() && val.is_none() {
                        continue;
                    }
                    let val = val.ok_or_else(|| Error::Invalid(format!("{}: missing field {}", c.name, f.name)))?;
                    self.write_value(w, &f.ty, val).map_err(|e| match e {
                        Error::Invalid(m) => Error::Invalid(format!("{}.{}: {m}", c.name, f.name)),
                        other => other,
                    })?;
                }
            }
        }
        Ok(())
    }

    fn write_value(&self, w: &mut Writer, ty: &FieldType, v: &Value) -> Result<()> {
        match (ty, v) {
            (FieldType::Int, Value::Int(x)) => w.i32(*x),
            (FieldType::Long, Value::Long(x)) => w.i64(*x),
            (FieldType::Double, Value::Double(x)) => w.f64(*x),
            (FieldType::String, Value::String(s)) => w.string(s),
            (FieldType::Bytes, Value::Bytes(b)) => w.bytes(b),
            (FieldType::Bool, Value::Bool(b)) => w.u32(if *b { BOOL_TRUE } else { BOOL_FALSE }),
            (FieldType::Object(_), Value::Object(_)) => self.write_boxed(w, v)?,
            (FieldType::Vector(inner), Value::Vector(items)) => {
                w.u32(VECTOR_ID);
                w.i32(items.len() as i32);
                for it in items {
                    self.write_value(w, inner, it)?;
                }
            }
            (t, v) => return Err(Error::Invalid(format!("expected {t:?}, got {v:?}"))),
        }
        Ok(())
    }
}
