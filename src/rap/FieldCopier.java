package rap;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Copies instance fields from one object to another.
 *
 * Starsector refuses to load mod classes that reference java.lang.reflect
 * directly, so the reflection types are only ever touched through method
 * handles (the same approach LunaLib uses).
 */
final class FieldCopier {

	private static final int STATIC = 0x0008;

	private static MethodHandle getDeclaredFields;
	private static MethodHandle setAccessible;
	private static MethodHandle getName;
	private static MethodHandle getModifiers;
	private static MethodHandle get;
	private static MethodHandle set;
	private static Throwable initError;

	static {
		try {
			ClassLoader boot = Class.class.getClassLoader();
			Class<?> field = Class.forName("java.lang.reflect.Field", false, boot);
			Class<?> fieldArray = Class.forName("[Ljava.lang.reflect.Field;", false, boot);
			MethodHandles.Lookup lookup = MethodHandles.lookup();
			getDeclaredFields = lookup.findVirtual(Class.class, "getDeclaredFields", MethodType.methodType(fieldArray));
			setAccessible = lookup.findVirtual(field, "setAccessible", MethodType.methodType(void.class, boolean.class));
			getName = lookup.findVirtual(field, "getName", MethodType.methodType(String.class));
			getModifiers = lookup.findVirtual(field, "getModifiers", MethodType.methodType(int.class));
			get = lookup.findVirtual(field, "get", MethodType.methodType(Object.class, Object.class));
			set = lookup.findVirtual(field, "set", MethodType.methodType(void.class, Object.class, Object.class));
		} catch (Throwable t) {
			initError = t;
		}
	}

	private FieldCopier() {
	}

	static boolean available() {
		return initError == null;
	}

	static Throwable initError() {
		return initError;
	}

	/** Copies every non-static field declared in {@code top} and its superclasses. */
	static void copy(Object from, Object to, Class<?> top) throws Throwable {
		for (Class<?> c = top; c != null && c != Object.class; c = c.getSuperclass()) {
			Object[] fields = (Object[]) getDeclaredFields.invoke(c);
			for (Object f : fields) {
				int mods = (Integer) getModifiers.invoke(f);
				if ((mods & STATIC) != 0) continue;
				setAccessible.invoke(f, true);
				set.invoke(f, to, get.invoke(f, from));
			}
		}
	}

	/** Reads one field declared in {@code owner} (or a superclass of it). */
	static Object read(Object from, Class<?> owner, String name) throws Throwable {
		for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
			Object[] fields = (Object[]) getDeclaredFields.invoke(c);
			for (Object f : fields) {
				if (!name.equals(getName.invoke(f))) continue;
				setAccessible.invoke(f, true);
				return get.invoke(f, from);
			}
		}
		throw new IllegalArgumentException("No field " + name + " in " + owner.getName());
	}
}
