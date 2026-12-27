package com.github.conditioner.artemis.mod.impl.waypoints

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class WaypointStore(private val file: Path) {
	private val waypoints = mutableListOf<Waypoint>()
	private val unreadLines = mutableListOf<String>()
	private var writable = true

	var revision = 0
		private set

	init {
		try {
			if (Files.exists(file)) Files.readAllLines(file).filter(String::isNotBlank).forEach(::read)
		} catch (failure: IOException) {
			writable = false
			System.err.println("[Artemis] Cannot load waypoints, so changes will not be saved: $failure")
		}
	}

	fun inWorld(world: String?): List<Waypoint> = waypoints.filter { it.world == world }

	fun add(waypoint: Waypoint) = change { waypoints.add(waypoint) }

	fun replace(previous: Waypoint, next: Waypoint) = change {
		val index = indexOf(previous)
		if (index >= 0) waypoints[index] = next else waypoints.add(next)
	}

	fun remove(waypoint: Waypoint) = change {
		val index = indexOf(waypoint)
		if (index >= 0) waypoints.removeAt(index)
	}

	fun replaceDeath(waypoint: Waypoint) = change {
		waypoints.removeAll { it.death && it.world == waypoint.world }
		waypoints.add(waypoint)
	}

	private fun indexOf(waypoint: Waypoint) = waypoints.indexOfFirst { it === waypoint }

	private fun read(line: String) {
		val waypoint = WaypointCodec.decode(line)
		if (waypoint == null) unreadLines.add(line) else waypoints.add(waypoint)
	}

	private inline fun change(edit: () -> Unit) {
		edit()
		revision++
		if (writable) save()
	}

	private fun save() {
		var pending: Path? = null
		try {
			val directory = file.toAbsolutePath().parent
			Files.createDirectories(directory)
			val temporary = Files.createTempFile(directory, ".artemis-waypoints-", ".tmp")
			pending = temporary
			Files.write(temporary, unreadLines + waypoints.map(WaypointCodec::encode))
			try {
				Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
			} catch (_: AtomicMoveNotSupportedException) {
				Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
			}
		} catch (failure: IOException) {
			System.err.println("[Artemis] Cannot save waypoints: $failure")
			try {
				pending?.let(Files::deleteIfExists)
			} catch (cleanup: IOException) {
				System.err.println("[Artemis] Cannot remove the temporary waypoint file: $cleanup")
			}
		}
	}
}
