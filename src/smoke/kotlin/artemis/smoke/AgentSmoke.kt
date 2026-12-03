package artemis.smoke

/** Native JVM smoke check for premain installation, without launching Minecraft. */
object AgentSmoke {
    @JvmStatic
    fun main(args: Array<String>) {
        for (thread in Thread.getAllStackTraces().keys) {
            if (thread.name == "Artemis-bootstrap" && thread.isDaemon) return
        }
        throw AssertionError("ArtemisAgent bootstrap thread was not installed")
    }
}
