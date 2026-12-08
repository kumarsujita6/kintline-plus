// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.engine;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Small reflection helpers. Hidden framework APIs drift between releases, so match loosely. */
final class Refl {
    private Refl() {}

    static Method find(Class<?> cls, String name, Object... args) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterTypes().length != args.length) continue;
                if (fits(m.getParameterTypes(), args)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        throw new IllegalStateException("no method " + cls.getName() + "." + name + "/" + args.length);
    }

    static Object call(Object target, String name, Object... args) {
        try {
            return find(target.getClass(), name, args).invoke(target, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e);
        }
    }

    static Object callStatic(Class<?> cls, String name, Object... args) {
        try {
            return find(cls, name, args).invoke(null, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e);
        }
    }

    static Object get(Object target, String field) {
        try {
            for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(field);
                    f.setAccessible(true);
                    return f.get(target);
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("no field " + field);
    }

    static int staticInt(String cls, String field, int fallback) {
        try {
            Field f = Class.forName(cls).getDeclaredField(field);
            f.setAccessible(true);
            return f.getInt(null);
        } catch (ReflectiveOperationException e) {
            return fallback;
        }
    }

    private static boolean fits(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Object a = args[i];
            Class<?> t = box(types[i]);
            if (a == null) {
                if (types[i].isPrimitive()) return false;
            } else if (!t.isInstance(a)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(Class<?> t) {
        if (!t.isPrimitive()) return t;
        if (t == int.class) return Integer.class;
        if (t == long.class) return Long.class;
        if (t == boolean.class) return Boolean.class;
        if (t == float.class) return Float.class;
        if (t == double.class) return Double.class;
        if (t == byte.class) return Byte.class;
        if (t == short.class) return Short.class;
        return Character.class;
    }
}
