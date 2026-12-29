package hu.elmdash.dashboard

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14.*
import android.opengl.GLES20.*
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.TextureView
import hu.elmdash.connection.CarAppearance
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/** Transient display state only. The indicators share one flash phase. */
internal data class ModelLights(val headlights: Boolean = false, val indicators: Boolean = false)

/** A transparent, demand-rendered surface so Compose can scroll, clip and overlay it. */
internal class KalosView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private var thread: HandlerThread? = null
    private var worker: Handler? = null
    private var renderer: KalosRenderer? = null
    private var frame: Runnable? = null
    @Volatile private var w = 0
    @Volatile private var h = 0
    @Volatile var appearance = CarAppearance()
        set(value) {
            if (field == value) return
            field = value
            requestFrame()
        }
    @Volatile var lights = ModelLights()
        set(value) {
            if (field == value) return
            field = value
            requestFrame()
        }
    @Volatile var yaw = 52f
        set(value) {
            if (field == value) return
            field = value
            requestFrame()
        }
    var onUnavailable: () -> Unit = {}

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    private fun requestFrame() {
        val draw = frame ?: return
        worker?.removeCallbacks(draw)
        worker?.post(draw)
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        w = width
        h = height
        val render = KalosRenderer(context.applicationContext)
        renderer = render
        fun failed() {
            post { if (renderer === render) onUnavailable() }
        }
        frame = Runnable { runCatching { render.draw(w, h, yaw, appearance, lights) }.onFailure { failed() } }
        val loop = HandlerThread("Kalos GL").apply { start() }
        thread = loop
        worker = Handler(loop.looper).apply {
            post {
                runCatching { render.create(texture) }.onFailure { failed() }
            }
        }
        requestFrame()
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        w = width
        h = height
        requestFrame()
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        val render = renderer
        val loop = thread
        frame?.let { worker?.removeCallbacks(it) }
        frame = null
        worker?.post {
            render?.close()
            texture.release()
            loop?.quitSafely()
        }
        renderer = null
        thread = null
        worker = null
        return false
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
}

// Headlamps, tail lamps, front/rear indicators and side repeaters in scripts/kalos.py.
private const val GLOW_POINTS = 10

private class KalosRenderer(private val context: Context) {
    private val display = eglGetDisplay(EGL_DEFAULT_DISPLAY)
    private var gl = EGL_NO_CONTEXT
    private var window = EGL_NO_SURFACE
    private var program = 0
    private var count = 0
    private var firstGlow = 0
    private var lightsLocation = -1
    private val plateTextureId = IntArray(1)
    private var renderedPlate: String? = null
    private var paintLocation = -1
    private var tintLocation = -1
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val inverseView = FloatArray(16)

    fun create(texture: SurfaceTexture) {
        check(eglInitialize(display, null, 0, null, 0))
        val options = arrayOfNulls<android.opengl.EGLConfig>(1)
        val found = IntArray(1)
        for (samples in listOf(4, 0)) {
            val attributes = intArrayOf(EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
                EGL_DEPTH_SIZE, 24, EGL_SAMPLES, samples, EGL_NONE)
            if (eglChooseConfig(display, attributes, 0, options, 0, 1, found, 0) && found[0] > 0) break
        }
        val config = checkNotNull(options[0])
        gl = eglCreateContext(display, config, EGL_NO_CONTEXT, intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE), 0)
        window = eglCreateWindowSurface(display, config, texture, intArrayOf(EGL_NONE), 0)
        check(eglMakeCurrent(display, window, window, gl))
        program = glCreateProgram()
        val ok = IntArray(1)
        fun shader(type: Int, id: Int) {
            val handle = glCreateShader(type)
            glShaderSource(handle, context.resources.openRawResource(id).bufferedReader().use { it.readText() })
            glCompileShader(handle)
            glGetShaderiv(handle, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] == GL_TRUE) { glGetShaderInfoLog(handle) }
            glAttachShader(program, handle)
            glDeleteShader(handle)
        }
        shader(GL_VERTEX_SHADER, R.raw.kalos_vert)
        shader(GL_FRAGMENT_SHADER, R.raw.kalos_frag)
        glLinkProgram(program)
        glGetProgramiv(program, GL_LINK_STATUS, ok, 0)
        check(ok[0] == GL_TRUE) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        val data = GZIPInputStream(context.resources.openRawResource(R.raw.kalos)).use { it.readBytes() }
        val bytes = ByteBuffer.allocateDirect(data.size).order(ByteOrder.LITTLE_ENDIAN).put(data)
        bytes.rewind()
        val vertices = bytes.int
        firstGlow = vertices - GLOW_POINTS
        val length = vertices * 28
        count = bytes.int
        val buffers = IntArray(2)
        glGenBuffers(2, buffers, 0)
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0])
        glBufferData(GL_ARRAY_BUFFER, length, bytes, GL_STATIC_DRAW)
        bytes.position(8 + length)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers[1])
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, count * 2, bytes, GL_STATIC_DRAW)
        fun attr(name: String, size: Int, offset: Int) {
            val location = glGetAttribLocation(program, name)
            glEnableVertexAttribArray(location)
            glVertexAttribPointer(location, size, GL_FLOAT, false, 28, offset)
        }
        attr("vertex", 3, 0)
        attr("normal", 3, 12)
        attr("material", 1, 24)
        lightsLocation = glGetUniformLocation(program, "lights")
        paintLocation = glGetUniformLocation(program, "paint")
        tintLocation = glGetUniformLocation(program, "rearTint")
        glActiveTexture(GL_TEXTURE0)
        glGenTextures(1, plateTextureId, 0)
        glBindTexture(GL_TEXTURE_2D, plateTextureId[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glUniform1i(glGetUniformLocation(program, "plate"), 0)
        glEnable(GL_DEPTH_TEST)
        glClearColor(0f, 0f, 0f, 0f)
        check(glGetError() == GL_NO_ERROR)
    }

    private fun updateAppearance(appearance: CarAppearance) {
        glUniform1f(tintLocation, if (appearance.tintedRearWindows) 1f else 0f)
        val rgb = appearance.rgb
        glUniform3f(paintLocation, (rgb shr 16) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f)
        if (renderedPlate == appearance.plate) return
        val image = plateTexture(appearance.plate)
        try {
            GLUtils.texImage2D(GL_TEXTURE_2D, 0, image, 0)
            glGenerateMipmap(GL_TEXTURE_2D)
            check(glGetError() == GL_NO_ERROR)
            renderedPlate = appearance.plate
        } finally {
            image.recycle()
        }
    }

    fun draw(width: Int, height: Int, yaw: Float, appearance: CarAppearance, lights: ModelLights) {
        if (width <= 0 || height <= 0 || count == 0) return
        updateAppearance(appearance)
        glViewport(0, 0, width, height)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val aspect = width.toFloat() / height
        val halfWidth = maxOf(2.225f, aspect * 1.155f) / 7.7f
        Matrix.frustumM(projection, 0, -halfWidth, halfWidth, -halfWidth/aspect, halfWidth/aspect, 1f, 18f)
        Matrix.setIdentityM(view, 0)
        Matrix.translateM(view, 0, 0f, 0f, -7.7f)
        Matrix.rotateM(view, 0, 13.5f, 1f, 0f, 0f)
        Matrix.rotateM(view, 0, yaw, 0f, 1f, 0f)
        Matrix.translateM(view, 0, 0f, -.665f, 0f)
        glUniformMatrix4fv(glGetUniformLocation(program, "projection"), 1, false, projection, 0)
        glUniformMatrix4fv(glGetUniformLocation(program, "view"), 1, false, view, 0)
        glUniform2f(glGetUniformLocation(program, "size"), width.toFloat(), height.toFloat())
        Matrix.invertM(inverseView, 0, view, 0)
        glUniform3fv(glGetUniformLocation(program, "camera"), 1, inverseView, 12)
        glUniform2f(lightsLocation, if (lights.headlights) 1f else 0f, if (lights.indicators) 1f else 0f)
        glDrawElements(GL_TRIANGLES, count, GL_UNSIGNED_SHORT, 0)
        if (lights.headlights || lights.indicators) {
            // Add the soft glow using the depth already written by the body and wheels.
            glDepthMask(false)
            glEnable(GL_BLEND)
            glBlendFunc(GL_ONE, GL_ONE)
            glDrawArrays(GL_POINTS, firstGlow, GLOW_POINTS)
            glDisable(GL_BLEND)
            glDepthMask(true)
        }
        check(eglSwapBuffers(display, window))
    }

    fun close() {
        if (plateTextureId[0] != 0) glDeleteTextures(1, plateTextureId, 0)
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT)
        if (window != EGL_NO_SURFACE) eglDestroySurface(display, window)
        if (gl != EGL_NO_CONTEXT) eglDestroyContext(display, gl)
        eglReleaseThread()
        eglTerminate(display)
    }
}
