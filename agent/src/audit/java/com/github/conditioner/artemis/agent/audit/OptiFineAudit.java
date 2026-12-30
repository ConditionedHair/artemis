package com.github.conditioner.artemis.agent.audit;

import java.io.File;
import java.util.List;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

public final class OptiFineAudit implements ITweaker {
	@Override
	public void acceptOptions(List<String> arguments, File game, File assets, String profile) {
	}

	@Override
	public void injectIntoClassLoader(LaunchClassLoader loader) {
		loader.addClassLoaderExclusion("com.github.conditioner.artemis.agent.audit.");
		loader.addClassLoaderExclusion("org.spongepowered.");
	}

	@Override
	public String getLaunchTarget() {
		return "com.github.conditioner.artemis.agent.audit.OptiFineAudit$Target";
	}

	@Override
	public String[] getLaunchArguments() {
		return new String[0];
	}

	public static final class Target {
		private Target() {
		}

		public static void main(String[] arguments) {
			MixinAudit.run(Launch.classLoader);
		}
	}
}
