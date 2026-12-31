package com.github.conditioner.artemis.mod.impl.volumetricclouds

import com.github.conditioner.artemis.mod.settings.Labeled

enum class CloudDetail(override val label: String, val spacing: Float) : Labeled {
	LOW("Low", 8.6f),
	MEDIUM("Medium", 7f),
	HIGH("High", 5.6f),
}
