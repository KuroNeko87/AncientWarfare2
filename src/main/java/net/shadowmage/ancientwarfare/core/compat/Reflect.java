package net.shadowmage.ancientwarfare.core.compat;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Calls public methods of a mod by name. They keep their names in the finished game, unlike Minecraft's. */
public final class Reflect {
	private static final Map<String, Method> METHODS = new ConcurrentHashMap<>();

	private Reflect() {}

	public static Class<?> type(String name) throws ClassNotFoundException {
		return Class.forName(name);
	}

	public static Object field(String type, String name) throws ReflectiveOperationException {
		return type(type).getField(name).get(null);
	}

	/** @param parameters type, value, type, value */
	public static Object call(Object on, String type, String name, Object... parameters) throws ReflectiveOperationException {
		Class<?>[] types = new Class<?>[parameters.length / 2];
		Object[] values = new Object[types.length];
		for (int i = 0; i < types.length; i++) {
			types[i] = (Class<?>) parameters[i * 2];
			values[i] = parameters[i * 2 + 1];
		}
		String key = type + "#" + name + Arrays.toString(types);
		Method method = METHODS.get(key);
		if (method == null) {
			method = type(type).getMethod(name, types);
			METHODS.put(key, method);
		}
		try {
			return method.invoke(on, values);
		}
		catch (InvocationTargetException e) {
			if (e.getCause() instanceof RuntimeException r) {
				throw r;
			}
			throw e;
		}
	}
}
