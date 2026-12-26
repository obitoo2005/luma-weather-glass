package dev.luma.weather

import android.content.Context
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

data class Pane(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float,
                val pressed: Float = 0f, val active: Float = 0f, val join: Float = -1f)
data class Frame(val panes: List<Pane> = emptyList(), val scale: Float = 1f,
                 val x: Float = 0f, val y: Float = 0f, val mode: Int = 0, val time: Float = 0f,
                 val tilt: Float = 0f, val touchX: Float = -500f, val touchY: Float = -500f,
                 val tint: Float = 0.45f, val quality: Int = 1, val wet: Float = 0f)

class Glass(context: Context) : GLSurfaceView(context), GLSurfaceView.Renderer {
    @Volatile private var frame = Frame()
    private var program = 0
    private var sky = -1
    private var sw = 1
    private var sh = 1
    private val uniform = mutableMapOf<String, Int>()
    private fun loc(key: String) = uniform.getOrPut(key) { glGetUniformLocation(program,key) }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8,8,8,0,0,0)
        preserveEGLContextOnPause = true
        setRenderer(this)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun show(next: Frame) { frame = next; requestRender() }

    private fun shader(kind: Int, text: String): Int {
        val id = glCreateShader(kind)
        glShaderSource(id,text)
        glCompileShader(id)
        val ok = IntArray(1)
        glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
        check(ok[0] == 1) { glGetShaderInfoLog(id) }
        return id
    }
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        sky = -1
        uniform.clear()
        program = glCreateProgram()
        glAttachShader(program,shader(GL_VERTEX_SHADER, """#version 300 es
            void main(){
                vec2 pos = vec2(float((gl_VertexID << 1) & 2),float(gl_VertexID & 2));
                gl_Position=vec4(pos*2.-1.,0.,1.);
            }"""))
        val fragment = resources.openRawResource(R.raw.glass).bufferedReader().use { it.readText() }
        glAttachShader(program,shader(GL_FRAGMENT_SHADER,fragment))
        glLinkProgram(program)
        val ok = IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0] == 1) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        val tex = IntArray(1)
        glGenTextures(1,tex,0)
        glBindTexture(GL_TEXTURE_2D,tex[0])
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
    }
    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        sw = w; sh = h
        glViewport(0,0,w,h)
    }
    override fun onDrawFrame(gl: GL10?) {
        val f = frame
        if (f.mode != sky) {
            val bitmap = Landscape.render(f.mode)
            GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0)
            glGenerateMipmap(GL_TEXTURE_2D)
            bitmap.recycle()
            sky = f.mode
        }
        glUniform2f(loc("resolution"),sw.toFloat(),sh.toFloat())
        glUniform3f(loc("layoutInfo"),f.x,f.y,f.scale)
        glUniform4f(loc("effects"),f.time,f.tilt,f.tint,f.wet)
        glUniform2f(loc("finger"),f.touchX,f.touchY)
        glUniform1i(loc("quality"),f.quality)
        glUniform1i(loc("appearance"),(f.mode-3).coerceAtLeast(0))
        glDisable(GL_SCISSOR_TEST)
        glDisable(GL_BLEND)
        glUniform1f(loc("radius"),-1f)
        glDrawArrays(GL_TRIANGLES,0,3)
        glEnable(GL_SCISSOR_TEST)
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        for (g in f.panes) {
            val pad = 15f
            val extra = if(g.join>=0f) 78f else 0f
            glScissor((f.x+(g.x-pad)*f.scale).toInt(), (sh-f.y-(g.y+g.h+pad)*f.scale).toInt(),
                ((g.w+extra+2*pad)*f.scale).toInt()+2, ((g.h+2*pad)*f.scale).toInt()+2)
            glUniform1f(loc("joinAmount"),g.join)
            glUniform4f(loc("rect"),g.x+g.w/2,g.y+g.h/2,g.w/2,g.h/2)
            glUniform1f(loc("radius"),g.r)
            glUniform2f(loc("state"),g.pressed,g.active)
            glDrawArrays(GL_TRIANGLES,0,3)
        }
    }
}
