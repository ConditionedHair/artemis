package com.github.conditioner.artemis.agent.mixin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collection;
import java.util.Collections;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.logging.LoggerAdapterConsole;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.IAdviceProvider;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IFeatureValidator;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.service.MixinServiceAbstract;

public final class AgentMixinService extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider {
	private final IContainerHandle container = new ContainerHandleVirtual(getName());

	IMixinTransformer createTransformer() {
		return getInternal(IMixinTransformerFactory.class).createTransformer();
	}

	@Override
	public String getName() {
		return "Artemis";
	}

	@Override
	public boolean isValid() {
		return true;
	}

	@Override
	protected ILogger createLogger(String name) {
		return new LoggerAdapterConsole(name);
	}

	@Override
	public IClassProvider getClassProvider() {
		return this;
	}

	@Override
	public IClassBytecodeProvider getBytecodeProvider() {
		return this;
	}

	@Override
	public ITransformerProvider getTransformerProvider() {
		return null;
	}

	@Override
	public IClassTracker getClassTracker() {
		return null;
	}

	@Override
	public IMixinAuditTrail getAuditTrail() {
		return null;
	}

	@Override
	public IFeatureValidator getFeatureValidator() {
		return null;
	}

	@Override
	public IAdviceProvider getAdviceProvider() {
		return null;
	}

	@Override
	public Collection<String> getPlatformAgents() {
		return Collections.emptyList();
	}

	@Override
	public IContainerHandle getPrimaryContainer() {
		return container;
	}

	@Override
	public InputStream getResourceAsStream(String name) {
		return ClassLoader.getSystemResourceAsStream(name);
	}

	@Override
	public URL[] getClassPath() {
		return new URL[0];
	}

	@Override
	public Class<?> findClass(String name) throws ClassNotFoundException {
		return findClass(name, true);
	}

	@Override
	public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
		return Class.forName(name, initialize, ClassLoader.getSystemClassLoader());
	}

	@Override
	public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
		return findClass(name, initialize);
	}

	@Override
	public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException {
		return getClassNode(name, true);
	}

	@Override
	public ClassNode getClassNode(String name, boolean runTransformers) throws ClassNotFoundException, IOException {
		return getClassNode(name, runTransformers, ClassReader.EXPAND_FRAMES);
	}

	@Override
	public ClassNode getClassNode(String name, boolean runTransformers, int readerFlags)
		throws ClassNotFoundException, IOException {
		try (InputStream input = getResourceAsStream(name.replace('.', '/') + ".class")) {
			if (input == null) throw new ClassNotFoundException(name);
			ByteArrayOutputStream content = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			for (int count = input.read(buffer); count >= 0; count = input.read(buffer)) {
				content.write(buffer, 0, count);
			}
			ClassNode node = new ClassNode();
			new ClassReader(content.toByteArray()).accept(node, readerFlags);
			return node;
		}
	}
}
