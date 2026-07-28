package com.cukkoo.beforeyouclick.client.render;

import java.util.function.Supplier;

final class IdentityRenderCache<K, V> {
    private K key;
    private long revision = Long.MIN_VALUE;
    private V value;

    V get(K requestedKey, long requestedRevision, Supplier<V> factory) {
        if (key != requestedKey || revision != requestedRevision) {
            key = requestedKey;
            revision = requestedRevision;
            value = factory.get();
        }
        return value;
    }

    void clear() {
        key = null;
        revision = Long.MIN_VALUE;
        value = null;
    }
}
