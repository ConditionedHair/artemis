package com.github.conditioner.artemis.agent.mixin;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;

public final class AgentPropertyService implements IGlobalPropertyService {
	private final Map<String, IPropertyKey> keys = new ConcurrentHashMap<>();
	private final Map<IPropertyKey, Object> values = new ConcurrentHashMap<>();

	@Override
	public IPropertyKey resolveKey(String name) {
		return keys.computeIfAbsent(name, Key::new);
	}

	@Override
	public <T> T getProperty(IPropertyKey key) {
		return getProperty(key, null);
	}

	@Override
	public void setProperty(IPropertyKey key, Object value) {
		if (value == null) values.remove(key);
		else values.put(key, value);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> T getProperty(IPropertyKey key, T fallback) {
		Object value = values.get(key);
		return value == null ? fallback : (T) value;
	}

	@Override
	public String getPropertyString(IPropertyKey key, String fallback) {
		Object value = values.get(key);
		return value == null ? fallback : value.toString();
	}

	private static final class Key implements IPropertyKey {
		private final String name;

		private Key(String name) {
			this.name = name;
		}

		@Override
		public String toString() {
			return name;
		}
	}
}
