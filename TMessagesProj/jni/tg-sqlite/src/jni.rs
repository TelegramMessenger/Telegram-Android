//! The few JNI calls the SQLite layer needs, called through the `JNINativeInterface_` function table.
//! Slot numbers were read off `struct JNINativeInterface_` in the JDK's jni.h (offsetof / pointer size).

use std::ffi::c_void;
use std::os::raw::c_char;

pub type JInt = i32;
pub type JLong = i64;
pub type JSize = i32;
pub type JByte = i8;
pub type JObject = *mut c_void;
pub type JClass = *mut c_void;
pub type JString = *mut c_void;
pub type JByteArray = *mut c_void;
/// `JNIEnv*` as seen from C: a pointer to a pointer to the function table.
pub type Env = *mut *const *const c_void;

const FIND_CLASS: usize = 6;
const THROW_NEW: usize = 14;
const NEW_STRING_UTF: usize = 167;
const GET_STRING_UTF_CHARS: usize = 169;
const RELEASE_STRING_UTF_CHARS: usize = 170;
const NEW_BYTE_ARRAY: usize = 176;
const SET_BYTE_ARRAY_REGION: usize = 208;
const GET_DIRECT_BUFFER_ADDRESS: usize = 230;

#[inline]
unsafe fn slot<T: Copy>(env: Env, index: usize) -> T {
    debug_assert_eq!(std::mem::size_of::<T>(), std::mem::size_of::<*const c_void>());
    let f = *(*env).add(index);
    std::mem::transmute_copy::<*const c_void, T>(&f)
}

pub unsafe fn find_class(env: Env, name: *const c_char) -> JClass {
    slot::<unsafe extern "C" fn(Env, *const c_char) -> JClass>(env, FIND_CLASS)(env, name)
}

pub unsafe fn throw_new(env: Env, class: JClass, message: *const c_char) -> JInt {
    slot::<unsafe extern "C" fn(Env, JClass, *const c_char) -> JInt>(env, THROW_NEW)(env, class, message)
}

pub unsafe fn new_string_utf(env: Env, utf: *const c_char) -> JString {
    slot::<unsafe extern "C" fn(Env, *const c_char) -> JString>(env, NEW_STRING_UTF)(env, utf)
}

pub unsafe fn get_string_utf_chars(env: Env, s: JString) -> *const c_char {
    slot::<unsafe extern "C" fn(Env, JString, *mut u8) -> *const c_char>(env, GET_STRING_UTF_CHARS)(
        env,
        s,
        std::ptr::null_mut(),
    )
}

pub unsafe fn release_string_utf_chars(env: Env, s: JString, chars: *const c_char) {
    slot::<unsafe extern "C" fn(Env, JString, *const c_char)>(env, RELEASE_STRING_UTF_CHARS)(env, s, chars)
}

pub unsafe fn new_byte_array(env: Env, len: JSize) -> JByteArray {
    slot::<unsafe extern "C" fn(Env, JSize) -> JByteArray>(env, NEW_BYTE_ARRAY)(env, len)
}

pub unsafe fn set_byte_array_region(env: Env, array: JByteArray, start: JSize, len: JSize, buf: *const JByte) {
    slot::<unsafe extern "C" fn(Env, JByteArray, JSize, JSize, *const JByte)>(env, SET_BYTE_ARRAY_REGION)(
        env, array, start, len, buf,
    )
}

pub unsafe fn get_direct_buffer_address(env: Env, buffer: JObject) -> *mut c_void {
    slot::<unsafe extern "C" fn(Env, JObject) -> *mut c_void>(env, GET_DIRECT_BUFFER_ADDRESS)(env, buffer)
}

/// A `GetStringUTFChars` result that is released on drop (also when a JNI exception is pending,
/// which `ReleaseStringUTFChars` permits).
pub struct Utf<'a> {
    env: Env,
    string: JString,
    chars: *const c_char,
    _scope: std::marker::PhantomData<&'a ()>,
}

impl<'a> Utf<'a> {
    pub unsafe fn new(env: Env, string: JString) -> Utf<'a> {
        let chars = if string.is_null() { std::ptr::null() } else { get_string_utf_chars(env, string) };
        Utf { env, string, chars, _scope: std::marker::PhantomData }
    }
    pub fn as_ptr(&self) -> *const c_char {
        self.chars
    }
    pub fn is_null(&self) -> bool {
        self.chars.is_null()
    }
}

impl Drop for Utf<'_> {
    fn drop(&mut self) {
        if !self.chars.is_null() {
            unsafe { release_string_utf_chars(self.env, self.string, self.chars) }
        }
    }
}
