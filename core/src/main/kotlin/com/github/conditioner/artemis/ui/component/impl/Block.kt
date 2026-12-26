package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.layout.DefaultLayout
import com.github.conditioner.artemis.ui.layout.Layout
import com.github.conditioner.artemis.ui.style.ComponentStyles

class Block(layout: Layout = DefaultLayout()) : ComponentWithChildren<ComponentStyles>() {
	init {
		this.layout = layout
	}
}
