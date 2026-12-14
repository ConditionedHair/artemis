package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.render.RenderAdjustment
import com.github.conditioner.artemis.ui.screen.Screen
import java.awt.Color

/** An ordered, acyclic hierarchy with bounds extending to its furthest child. */
open class ElementGroup(
	localName: String,
	x: Double,
	y: Double,
	xScale: Double,
	yScale: Double,
	color: Color,
	vararg children: DrawableElement,
) : DrawableElement(localName, x, y, xScale, yScale, color) {
	protected val directChildren = mutableListOf<DrawableElement>()
	protected val allChildren = mutableListOf<DrawableElement>()

	init {
		addChildren(*children)
	}

	open fun addChildren(vararg children: DrawableElement) {
		children.forEach(::addChild)
	}

	/** Adds a child, preserving an existing binding, then refreshes the descendant cache. */
	open fun addChild(child: DrawableElement?): MutableList<DrawableElement> {
		if (child == null) throw NullPointerException("child")
		directChildren.add(child)
		if (isUpdated && !child.isUpdated) child.update(screen, this, name)
		val addedElements =
			buildList {
				add(child)
				if (child is ElementGroup) addAll(child.updateAllChildren())
			}.toMutableList()
		updateAllChildren()
		return addedElements
	}

	/** Removes only the first matching direct child; does not refresh the cache. */
	open fun removeChild(child: DrawableElement) {
		directChildren.remove(child)
	}

	override val width: Double
		get() =
			directChildren.fold(0.0) { width, child ->
				maxOf(child.left + child.width - left, width)
			}

	override val height: Double
		get() =
			directChildren.fold(0.0) { height, child ->
				maxOf(child.top + child.height - top, height)
			}

	override fun update(screen: Screen?, parent: ElementGroup?, parentName: String?) {
		super.update(screen, parent, parentName)
		for (child in directChildren) child.update(screen, this, name)
	}

	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		for (child in directChildren) child.render()
	}

	/** Matches a fragment of bound qualified names, rather than exact names. */
	open fun renderWith(nameFragment: String, vararg adjustments: RenderAdjustment) {
		renderFiltered(nameFragment, true, *adjustments)
	}

	open fun renderWithout(nameFragment: String, vararg adjustments: RenderAdjustment) {
		renderFiltered(nameFragment, false, *adjustments)
	}

	private fun renderFiltered(
		nameFragment: String,
		includeMatches: Boolean,
		vararg adjustments: RenderAdjustment,
	) {
		for (adjustment in adjustments) adjustment.apply()
		try {
			// Per-frame render path: keep the allocation-free loop.
			for (child in directChildren) {
				if (child.name.orEmpty().contains(nameFragment) == includeMatches) child.render()
			}
		} finally {
			for (adjustment in adjustments) adjustment.restore()
		}
	}

	/** Searches the current cache by relative qualified name. */
	open fun getElement(relativeName: String): DrawableElement? =
		allChildren.firstOrNull { element ->
			val qualified = element.name ?: return@firstOrNull false
			qualified == relativeName || qualified.removePrefix("$name.") == relativeName
		}

	/** Returns the live cache in descendant-before-group order without refreshing ancestors. */
	open fun updateAllChildren(): MutableList<DrawableElement> {
		allChildren.clear()
		for (child in directChildren) {
			if (child is ElementGroup) allChildren.addAll(child.updateAllChildren())
			allChildren.add(child)
		}
		return allChildren
	}
}
