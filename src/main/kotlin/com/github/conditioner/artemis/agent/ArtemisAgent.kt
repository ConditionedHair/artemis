package com.github.conditioner.artemis.agent

import java.io.File
import java.lang.instrument.ClassFileTransformer
import java.lang.instrument.Instrumentation
import java.lang.reflect.InvocationTargetException
import java.net.URL
import java.security.ProtectionDomain
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Bootstrap with no game dependencies. Runtime classes must be defined by the game loader. */
object ArtemisAgent {
    @JvmStatic
    fun premain(arguments: String?, instrumentation: Instrumentation) {
        val options = AgentArguments.parse(arguments)
        check(instrumentation.isRetransformClassesSupported) {
            "Artemis requires a JVM supporting class retransformation"
        }
        // Register synchronously: the asynchronous game-loader bootstrap can run too late
        // to patch OptiFine's first display initialisation.
        instrumentation.addTransformer(OptiFineWindowTransformer())
        val gameLoader = AtomicReference<ClassLoader>()
        val found = CountDownLatch(1)
        val watcher =
            object : ClassFileTransformer {
                override fun transform(
                    loader: ClassLoader?,
                    name: String?,
                    type: Class<*>?,
                    domain: ProtectionDomain?,
                    bytes: ByteArray,
                ): ByteArray? {
                    if (loader != null && name == "net/minecraft/client/main/Main") {
                        gameLoader.compareAndSet(null, loader)
                        found.countDown()
                    }
                    return null
                }
            }
        instrumentation.addTransformer(watcher)
        for (loaded in instrumentation.allLoadedClasses) {
            if (loaded.name == "net.minecraft.client.main.Main" && loaded.classLoader != null) {
                gameLoader.compareAndSet(null, loaded.classLoader)
                found.countDown()
            }
        }
        Thread(
                {
                    try {
                        check(found.await(60, TimeUnit.SECONDS)) {
                            "Minecraft entry point was not loaded within 60 seconds"
                        }
                        val loader = checkNotNull(gameLoader.get())
                        Thread.currentThread().contextClassLoader = loader
                        val location = ArtemisAgent::class.java.protectionDomain.codeSource.location
                        // LaunchWrapper exposes addURL publicly. Ordinary application loaders
                        // already see us.
                        try {
                            loader.javaClass
                                .getMethod("addURL", URL::class.java)
                                .invoke(loader, location)
                        } catch (_: NoSuchMethodException) {
                            // No mutation of JDK internals is necessary.
                        }
                        val runtime =
                            Class.forName(
                                "com.github.conditioner.artemis.client.ArtemisClient",
                                true,
                                loader,
                            )
                        check(runtime.classLoader === loader) {
                            "Artemis runtime must be defined by the Minecraft class loader"
                        }
                        runtime
                            .getMethod(
                                "initialize",
                                Instrumentation::class.java,
                                String::class.java,
                                String::class.java,
                                Array<File>::class.java,
                            )
                            .invoke(
                                null,
                                instrumentation,
                                options.version,
                                options.mapping,
                                options.externalMods,
                            )
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    } catch (failure: Throwable) {
                        val cause =
                            if (failure is InvocationTargetException) failure.cause ?: failure
                            else failure
                        System.err.println("[Artemis] Failed to initialise: $cause")
                        cause.printStackTrace(System.err)
                    } finally {
                        instrumentation.removeTransformer(watcher)
                    }
                },
                "Artemis-bootstrap",
            )
            .apply {
                isDaemon = true
                start()
            }
    }
}
