package dev.luma.weather

import android.graphics.*
import kotlin.math.*

/** Rounded line symbols and small, layered weather illustrations on a 24-unit grid. */
class Symbols {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    fun draw(c: Canvas, name: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE) {
        c.save()
        c.translate(x-size/2,y-size/2)
        c.scale(size/24,size/24)
        val pearl=color==0xFF101D31.toInt()
        p.style = Paint.Style.STROKE
        p.color = color
        p.strokeWidth = 1.85f
        fun line(x: Int,y: Int,a: Int,b: Int) = c.drawLine(x.toFloat(),y.toFloat(),a.toFloat(),b.toFloat(),p)
        fun ring(x: Int,y: Int,r: Float) = c.drawCircle(x.toFloat(),y.toFloat(),r,p)
        fun path(draw: Path.()->Unit) = c.drawPath(Path().apply(draw),p)
        fun cloud() = path {
            moveTo(6f,19f)
            cubicTo(.5f,19f,.2f,10.5f,6.1f,10.5f)
            cubicTo(6.6f,3f,17.5f,3f,18.1f,10.5f)
            cubicTo(24f,10.5f,24f,19f,18f,19f)
            close()
        }
        fun sun() {
            p.color = if(pearl) 0xFFFFA522.toInt() else 0xFFFFD264.toInt()
            p.style = Paint.Style.FILL
            ring(12,12,6.4f)
            p.strokeWidth = 1.8f
            repeat(8) { line(12,1,12,3);c.rotate(45f,12f,12f) }
        }
        fun moon() {
            p.style = Paint.Style.FILL
            p.color = if(pearl) 0xFF576BD2.toInt() else 0xFFFFEAC1.toInt()
            path {
                moveTo(15.7f,2.5f)
                cubicTo(4f,-1f,-3f,15f,8f,20.6f)
                cubicTo(13f,23.1f,20.1f,20.5f,21.4f,14.5f)
                cubicTo(13.7f,17.4f,9.1f,7.5f,15.7f,2.5f)
            }
        }
        when(name) {
            "cloud" -> cloud()
            "pin" -> { ring(12,10,2.7f);path {
                moveTo(12f,22f);cubicTo(-13f,-2f,37f,-2f,12f,22f);close()
            } }
            "settings" -> { line(3,7,6,7);ring(9,7,2.8f);line(12,7,21,7)
                line(3,17,12,17);ring(15,17,2.8f);line(18,17,21,17) }
            "search" -> {ring(10,10,7.4f);line(16,16,22,22)}
            "close" -> {line(5,5,19,19);line(5,19,19,5)}
            "left" -> {line(15,5,8,12);line(8,12,15,19)}
            "right" -> {line(9,5,16,12);line(16,12,9,19)}
            "down" -> {line(5,9,12,16);line(12,16,19,9)}
            "check" -> {line(4,12,10,18);line(10,18,21,6)}
            "clock" -> {ring(12,12,9.6f);line(12,6,12,12);line(12,12,16,14)}
            "calendar" -> {
                c.drawRoundRect(3f,5f,21f,21f,4f,4f,p)
                line(3,10,21,10);line(8,3,8,7);line(16,3,16,7)
                line(8,14,10,14);line(14,14,16,14);line(8,17,10,17)
            }
            "wind" -> path {
                moveTo(3f,8f);lineTo(12f,8f);cubicTo(18f,8f,14f,0f,10.7f,4.4f)
                moveTo(2f,12f);lineTo(19f,12f);cubicTo(24f,12f,22f,6f,19f,7f)
                moveTo(5f,16f);lineTo(15f,16f);cubicTo(20f,16f,17f,23f,13.8f,20f)
            }
            "drop" -> path {
                moveTo(12f,2f);cubicTo(10f,5.5f,4.5f,11f,4.5f,15f)
                cubicTo(4.5f,24f,19.5f,24f,19.5f,15f)
                cubicTo(19.5f,11f,14f,5.5f,12f,2f)
            }
            "umbrella" -> path {
                moveTo(2f,12f);cubicTo(2f,0f,22f,0f,22f,12f);close()
                moveTo(12f,2f);lineTo(12f,18f);cubicTo(12f,22f,7f,22f,7f,19f)
            }
            "sun" -> sun()
            "moon" -> moon()
            else -> {
                if (name == "part" || name == "eve") {
                    c.save();c.translate(7f,-1f);c.scale(.72f,.72f)
                    if (name=="part") sun() else moon()
                    c.restore()
                }
                if(name in listOf("rain","snow","bolt")) c.translate(0f,-3f)
                if(name=="part" || name=="eve") { c.translate(0f,5f);c.scale(.86f,.86f) }
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(0f,7f,0f,20f,if(pearl) 0xFFA6CDF1.toInt() else Color.WHITE,if(pearl) 0xFF5895CF.toInt() else 0xFFB7D9FA.toInt(),Shader.TileMode.CLAMP)
                cloud()
                p.shader = null
                p.color = 0xFF8DDBFF.toInt()
                when (name) {
                    "rain" -> {line(8,21,7,24);line(13,21,12,24);line(18,21,17,24)}
                    "snow" -> {ring(7,22,1.25f);ring(12,24,1.25f);ring(17,22,1.25f)}
                    "bolt" -> {p.color=0xFFFFCE60.toInt();path {
                        moveTo(13f,14f);lineTo(8f,21f);lineTo(12f,21f);lineTo(10f,27f);lineTo(17f,18f);lineTo(13f,18f);close()
                    }}
                }
            }
        }
        c.restore()
    }
}
fun symbol(code: Int, day: Boolean=true) = when(code) {
    0,1 -> if(day) "sun" else "moon"
    2 -> if(day) "part" else "eve"
    3,45,48 -> "overcast"
    in 71..77,85,86 -> "snow"
    in 95..99 -> "bolt"
    else -> "rain"
}
