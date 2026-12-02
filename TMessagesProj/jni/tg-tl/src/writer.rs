pub struct Writer {
    buf: Vec<u8>,
}

impl Writer {
    pub fn new() -> Self {
        Writer { buf: Vec::new() }
    }
    pub fn into_inner(self) -> Vec<u8> {
        self.buf
    }
    pub fn i32(&mut self, v: i32) {
        self.buf.extend_from_slice(&v.to_le_bytes());
    }
    pub fn u32(&mut self, v: u32) {
        self.i32(v as i32);
    }
    pub fn i64(&mut self, v: i64) {
        self.buf.extend_from_slice(&v.to_le_bytes());
    }
    pub fn f64(&mut self, v: f64) {
        self.i64(v.to_bits() as i64);
    }
    pub fn bytes(&mut self, data: &[u8]) {
        let header = if data.len() <= 253 {
            self.buf.push(data.len() as u8);
            1
        } else {
            self.buf.push(254);
            self.buf.extend_from_slice(&(data.len() as u32).to_le_bytes()[..3]);
            4
        };
        self.buf.extend_from_slice(data);
        let pad = (4 - (data.len() + header) % 4) % 4;
        self.buf.extend(std::iter::repeat(0u8).take(pad));
    }
    pub fn string(&mut self, s: &str) {
        self.bytes(s.as_bytes());
    }
}

impl Default for Writer {
    fn default() -> Self {
        Self::new()
    }
}
