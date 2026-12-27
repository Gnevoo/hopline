// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.boot;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;

@SuppressWarnings("unchecked")
public final class MixinProperties implements IGlobalPropertyService {
    private static final Map<String, Object> VALUES = new ConcurrentHashMap<>();

    private static final class Key implements IPropertyKey {
        private final String name;
        Key(String name) { this.name = name; }
        @Override public String toString() { return name; }
    }

    @Override public IPropertyKey resolveKey(String name) { return new Key(name); }
    @Override public <T> T getProperty(IPropertyKey key) { return (T) VALUES.get(key.toString()); }
    @Override public void setProperty(IPropertyKey key, Object value) {
        if (value == null) VALUES.remove(key.toString()); else VALUES.put(key.toString(), value);
    }
    @Override public <T> T getProperty(IPropertyKey key, T fallback) { return (T) VALUES.getOrDefault(key.toString(), fallback); }
    @Override public String getPropertyString(IPropertyKey key, String fallback) {
        Object value = VALUES.get(key.toString());
        return value == null ? fallback : value.toString();
    }
}
