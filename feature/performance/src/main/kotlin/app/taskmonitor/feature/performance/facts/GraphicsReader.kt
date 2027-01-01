package app.taskmonitor.feature.performance.facts

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLDisplay
import android.opengl.GLES20

/** Only a running driver knows the name of the chip, so it gets a picture of one pixel to draw on. */
internal fun readGraphics(): GraphicsFacts? {
    val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, null, 0, null, 0)) return null
    val config = chooseConfig(display) ?: return null
    val context = EGL14.eglCreateContext(
        display,
        config,
        EGL14.EGL_NO_CONTEXT,
        intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
        0,
    )
    val surface = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
    try {
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null
        val name = GLES20.glGetString(GLES20.GL_RENDERER) ?: return null
        return GraphicsFacts(name, GLES20.glGetString(GLES20.GL_VERSION).orEmpty())
    } finally {
        // The display itself stays: the window of the app draws through it too.
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}

private fun chooseConfig(display: EGLDisplay): EGLConfig? {
    val wanted = intArrayOf(
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE,
    )
    val found = arrayOfNulls<EGLConfig>(1)
    val count = IntArray(1)
    val isFound = EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, count, 0) && count[0] > 0
    return if (isFound) found[0] else null
}
