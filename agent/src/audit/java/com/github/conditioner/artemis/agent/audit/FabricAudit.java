package com.github.conditioner.artemis.agent.audit;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

public final class FabricAudit implements PreLaunchEntrypoint {
	@Override
	public void onPreLaunch() {
		MixinAudit.run(FabricAudit.class.getClassLoader());
	}
}
