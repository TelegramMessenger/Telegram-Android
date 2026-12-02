// Glue between the Rust SQLite layer (tg-sqlite) and the tgnet buffer pool.
// The Rust side copies a blob into a pooled NativeByteBuffer; Java wraps the returned address with
// NativeByteBuffer.wrap(), exactly as it did for the former SqliteWrapper.cpp.
#include <cstdint>
#include "tgnet/NativeByteBuffer.h"
#include "tgnet/BuffersStorage.h"

extern "C" int64_t tg_native_buffer_alloc(uint32_t length, uint8_t **bytes) {
    NativeByteBuffer *buffer = BuffersStorage::getInstance().getFreeBuffer(length);
    if (buffer == nullptr) {
        return 0;
    }
    *bytes = buffer->bytes();
    return (int64_t) (intptr_t) buffer;
}
