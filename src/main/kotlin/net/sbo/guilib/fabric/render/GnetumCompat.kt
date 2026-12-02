package net.sbo.guilib.fabric.render

import net.fabricmc.loader.api.FabricLoader
import net.sbo.guilib.core.Log
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/**
 * Gnetum (https://github.com/decce6/Gnetum) draws the HUD into a cached image every few frames. For a HUD element it
 * does not cache (HUDs it can't name are not cached by default) it cancels the element's `GuiRenderState.add*` calls,
 * queues them and adds them again after the HUD, under the cached image.
 *
 * Our elements skip `GuiRenderState.addGuiElement` (see [CommandRenderer]), so Gnetum never sees them: they land in
 * the cached image while the Minecraft-font text, items and images around them are queued, and the cached image then
 * covers that text. While Gnetum is queueing, [deferring] is true and our elements go through `addGuiElement` too,
 * so Gnetum queues them in the same order as the rest.
 */
internal object GnetumCompat {
    private val rendering: MethodHandle?
    private val uncached: MethodHandle?

    init {
        var r: MethodHandle? = null
        var u: MethodHandle? = null
        if (FabricLoader.getInstance().isModLoaded("gnetum")) {
            try {
                val cls = Class.forName("me.decce.gnetum.Gnetum")
                val lookup = MethodHandles.publicLookup()
                r = lookup.findStaticGetter(cls, "rendering", Boolean::class.javaPrimitiveType)
                u = lookup.findStatic(cls, "isCurrentElementUncached", MethodType.methodType(Boolean::class.javaPrimitiveType))
            } catch (e: Throwable) {
                Log.warn("Gnetum is installed but its API changed, overlays may draw over their text: $e")
                r = null
                u = null
            }
        }
        rendering = r
        uncached = u
    }

    /** Gnetum is queueing what the current HUD element adds, to add it again after its cached image. */
    val deferring: Boolean
        get() {
            val r = rendering ?: return false
            return try {
                r.invoke() as Boolean && uncached!!.invoke() as Boolean
            } catch (_: Throwable) {
                false
            }
        }
}
