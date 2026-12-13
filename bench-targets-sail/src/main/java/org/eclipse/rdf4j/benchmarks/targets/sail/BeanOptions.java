/*
 * Copyright (c) 2026 Eclipse RDF4J contributors.
 * SPDX-License-Identifier: BSD-3-Clause
 * AI Disclosure: This file was largely generated with Claude Code (Claude Opus 5.5).
 */
package org.eclipse.rdf4j.benchmarks.targets.sail;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Applies target options to a store or config object through its public setters ({@code forceSync=true} calls
 * {@code setForceSync(true)}), and reads back its simple properties as the effective configuration. This keeps the
 * targets independent of the settings a particular RDF4J version offers.
 */
final class BeanOptions {

	private static final Set<String> IGNORED_PROPERTIES = Set.of("dataDir", "class", "writable", "initialized");

	private BeanOptions() {
	}

	static void apply(Object bean, Map<String, String> options, String targetName) {
		for (Map.Entry<String, String> option : options.entrySet()) {
			Method setter = findSetter(bean.getClass(), option.getKey());
			if (setter == null) {
				throw new IllegalArgumentException("Target " + targetName + ": unknown option '" + option.getKey()
						+ "'; settable properties of " + bean.getClass().getSimpleName() + ": "
						+ settableProperties(bean.getClass()));
			}
			try {
				setter.invoke(bean, convert(option.getValue(), setter.getParameterTypes()[0]));
			} catch (IllegalAccessException | InvocationTargetException e) {
				throw new IllegalArgumentException("Target " + targetName + ": cannot set " + option.getKey() + "="
						+ option.getValue() + ": " + e.getCause(), e);
			}
		}
	}

	/** Simple-valued properties (primitives, wrappers, strings, enums) readable through getters. */
	static Map<String, String> describe(Object bean) {
		Map<String, String> result = new TreeMap<>();
		for (Method m : bean.getClass().getMethods()) {
			if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || !isSimple(m.getReturnType())) {
				continue;
			}
			String property = propertyName(m.getName(), m.getReturnType());
			if (property == null || IGNORED_PROPERTIES.contains(property)) {
				continue;
			}
			try {
				Object value = m.invoke(bean);
				if (value != null) {
					result.put(property, value.toString());
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				// property not readable in the current state; skip it
			}
		}
		return result;
	}

	private static String propertyName(String methodName, Class<?> type) {
		String rest;
		if (methodName.startsWith("get") && methodName.length() > 3) {
			rest = methodName.substring(3);
		} else if (methodName.startsWith("is") && methodName.length() > 2
				&& (type == boolean.class || type == Boolean.class)) {
			rest = methodName.substring(2);
		} else {
			return null;
		}
		return Character.toLowerCase(rest.charAt(0)) + rest.substring(1);
	}

	private static Method findSetter(Class<?> type, String property) {
		String name = "set" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
		for (Method m : type.getMethods()) {
			if (m.getName().equals(name) && m.getParameterCount() == 1 && isSimple(m.getParameterTypes()[0])) {
				return m;
			}
		}
		return null;
	}

	private static Set<String> settableProperties(Class<?> type) {
		Set<String> names = new TreeSet<>();
		for (Method m : type.getMethods()) {
			if (m.getName().startsWith("set") && m.getName().length() > 3 && m.getParameterCount() == 1
					&& isSimple(m.getParameterTypes()[0])) {
				String rest = m.getName().substring(3);
				names.add(Character.toLowerCase(rest.charAt(0)) + rest.substring(1));
			}
		}
		return names;
	}

	private static boolean isSimple(Class<?> t) {
		return t.isPrimitive() && t != void.class || t == String.class || t == Boolean.class || t == Integer.class
				|| t == Long.class || t == Double.class || t.isEnum();
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static Object convert(String value, Class<?> type) {
		String v = value.trim();
		if (type == String.class) {
			return value;
		}
		if (type == boolean.class || type == Boolean.class) {
			if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) {
				throw new IllegalArgumentException("Not a boolean: " + value);
			}
			return Boolean.parseBoolean(v);
		}
		if (type == int.class || type == Integer.class) {
			return Integer.parseInt(v);
		}
		if (type == long.class || type == Long.class) {
			return Long.parseLong(v);
		}
		if (type == double.class || type == Double.class) {
			return Double.parseDouble(v);
		}
		if (type.isEnum()) {
			return Enum.valueOf((Class<Enum>) type, v);
		}
		throw new IllegalArgumentException("Unsupported option type " + type);
	}
}
