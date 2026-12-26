package dev.luma.weather

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** An original landscape in normalized coordinates. Only rasterized on a sky change. */
object Landscape {
    // The studio themes use broad, curved light bands. The shader animates their
    // coordinates and refracts the same image through the controls.
    private fun studio(mode: Int): Bitmap {
        val b=Bitmap.createBitmap(640,1280,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        if(mode==5) { c.drawColor(Color.BLACK); return b }
        val pearl=mode==4
        c.drawColor(if(pearl) Color.WHITE else 0xFF060713.toInt())
        fun glow(x: Float,y: Float,r: Float,col: Int) {
            p.shader=RadialGradient(x,y,r,col,col and 0xFFFFFF,Shader.TileMode.CLAMP)
            c.drawCircle(x,y,r,p)
        }
        if(pearl) {
            glow(650f,410f,525f,0xBED7EAFF.toInt())
            glow(20f,970f,510f,0xB6DFE2FF.toInt())
        } else {
            glow(545f,356f,566f,0xD35439C8.toInt())
            glow(60f,745f,556f,0xBE164DA8.toInt())
            glow(674f,1030f,544f,0xBD862E7A.toInt())
        }
        for(i in 0..3) {
            val y=480f+i*156
            val edge=Path().apply {
                moveTo(-50f,y+225)
                cubicTo(210f,y-165,425f,y+206,715f,y-298)
                lineTo(715f,1460f);lineTo(-50f,1460f);close()
            }
            c.save();c.clipPath(edge)
            val col=if(pearl) 0xF0FFFFFF.toInt() else listOf(0xBCC58CFF,0xAE5BCAFF,0xCB7555FF,0xABFF77CC)[i].toInt()
            glow(485f,y-58,330f,col)
            glow(120f,y+8,235f,if(pearl) 0x5596BBE6 else 0x80293290.toInt())
            c.restore()
        }
        return b
    }
    fun render(mode: Int): Bitmap {
        if(mode>=4) return studio(mode)
        val bitmap = Bitmap.createBitmap(1080, 2048, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(1.08f, 2.048f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val random = Random(392)
        val night = mode == 1
        val storm = mode == 2
        val colors = when(mode) {
            1 -> listOf("081538","233A78","765EAA","E594A1","665687","32366C","181F47","0D1836","0B1029")
            2 -> listOf("172E50","436589","83A4BB","E6C9AE","8294AC","465E7B","243A58","11263E","081D33")
            3 -> listOf("115098","368AD1","7CCFF0","FFE8AE","88B6CE","417DA3","1B547F","123957","08273E")
            else -> listOf("182F74","506EBC","D796AF","FFBE76","DE8997","9A628C","5E467E","2D3160","10193D")
        }.map { Color.parseColor("#" + it) }
        fun fill(col: Int) { p.shader = null; p.color = col }
        fun grad(a: Float, b: Float, vararg stops: Int) {
            p.color = Color.WHITE
            p.shader = LinearGradient(0f,a,0f,b, stops, null, Shader.TileMode.CLAMP)
        }
        grad(0f, 470f, colors[0], colors[1], colors[2], colors[3])
        canvas.drawRect(0f,0f,1000f,600f,p)
        if (night || mode == 0) repeat(170) {
            val y = random.nextFloat()*315
            fill(Color.argb(random.nextInt(30,190),245,249,255))
            val x = random.nextFloat()*1000
            val r = random.nextFloat()*1.7f+.35f
            canvas.drawOval(x-r,y-r*.53f,x+r,y+r*.53f,p)
        }
        val sx = 742f
        val sy = if (night) 247f else 318f
        canvas.save()
        canvas.translate(sx, sy)
        canvas.scale(1f, .527f)
        p.color = Color.WHITE
        p.shader = RadialGradient(0f,0f,490f, if(night) intArrayOf(0x90A6E3FF.toInt(),0x3276A8FF,0x00598AFF)
            else intArrayOf(0xFFFFF1B3.toInt(),0x88FFB466.toInt(),0x00FFB467),null, Shader.TileMode.CLAMP)
        canvas.drawCircle(0f,0f,490f,p)
        fill(if (night) 0xFFF5F6FF.toInt() else 0xFFFFF5CB.toInt())
        if (!storm) canvas.drawCircle(0f,0f,if(night) 63f else 87f,p)
        canvas.restore()
        // Scattered wind-swept clouds with fine lit edges.
        repeat(if(storm) 36 else 17) {
            val x = random.nextFloat()*1320 - 160
            val y = random.nextFloat()*220+158
            val w = 85 + random.nextFloat()*360
            val h = (3 + random.nextFloat()*14) * (if (storm) 2 else 1)
            val path = Path().apply {
                moveTo(x-w*.56f,y)
                cubicTo(x-w*.25f,y-h*.14f,x-w*.09f,y-h*1.45f,x+w*.12f,y-h*.42f)
                quadTo(x+w*.21f,y-h*.56f,x+w*.45f,y)
                quadTo(x,y+h*.35f,x-w*.56f,y)
            }
            grad(y-h,y+h*.2f, if(storm) 0x70536C88 else 0x11FFF6F1, if(night) 0x195799E0 else 0x52FFF0DC)
            canvas.drawPath(path,p)
        }
        // Recursively displaced ridges, with lit, folded facets facing the sun.
        fun ridge(points: List<Int>, color: Int, base: Int, rough: Float, trees: Boolean = false) {
            val heights = FloatArray(1001)
            fun split(a: Int,b: Int,lo: Float,hi: Float) {
                heights[a] = lo
                heights[b] = hi
                if (b-a <= 1) return
                val m = (a+b)/2
                val y = (lo+hi)/2 + (random.nextFloat()-.5f)*(b-a).toFloat().pow(.78f)*rough
                split(a,m,lo,y)
                split(m,b,y,hi)
            }
            for (i in 1 until points.size) split((i-1)*1000/(points.size-1),i*1000/(points.size-1),
                points[i-1].toFloat(),points[i].toFloat())
            val path = Path().apply {
                moveTo(0f,550f)
                for(i in 0..1000) lineTo(i.toFloat(),heights[i])
                lineTo(1000f,550f);close()
            }
            grad(heights.min(),535f,color,base)
            canvas.drawPath(path,p)
            if (!trees) {
                canvas.save()
                canvas.clipPath(path)
                for(i in 5..995 step 5) {
                    if (heights[i-4] > heights[i]) continue
                    val x = i.toFloat()
                    val y = heights[i]
                    fill(Color.argb(random.nextInt(6,34),255,215,190))
                    val facet = Path().apply {
                        moveTo(x,y-1);lineTo(x+8,y-1);lineTo(x+random.nextInt(8,90),y+random.nextInt(12,67));close()
                    }
                    canvas.drawPath(facet,p)
                }
                canvas.restore()
            } else {
                fill(color)
                for(i in 0..1000 step 2) {
                    val x = i.toFloat()
                    val y = heights[i]+2
                    val h = random.nextFloat()*max(1f,526-y)*.20f
                    canvas.drawPath(Path().apply {
                        moveTo(x-3,y);lineTo(x,y-h);lineTo(x+3,y);close()
                    },p)
                }
            }
        }
        ridge(listOf(354,378,338,395,366,407,389,415,382,346,305),colors[4],colors[3],.52f)
        ridge(listOf(383,332,384,365,416,432,414,440,402,389,370),colors[5],colors[4],.48f)
        ridge(listOf(376,400,438,452,471,462,470,441,427,391,349),colors[6],colors[5],.29f)
        ridge(listOf(408,425,459,477,504,515,505,485,452,438,411),colors[7],colors[6],.16f,true)
        ridge(listOf(449,484,505,519,532,540,534,515,505,471,455),colors[8],colors[7],.095f,true)
        // Mirror the sky in a lake, then lay glints and a deepening wash over it.
        val reflection = Bitmap.createBitmap(bitmap,0,0,1080,1100)
        canvas.save()
        canvas.translate(0f,1074f);canvas.scale(1f,-1f)
        canvas.drawBitmap(reflection,null,RectF(0f,0f,1000f,537f),p.apply { shader=null; color=Color.WHITE })
        canvas.restore()
        reflection.recycle()
        grad(537f,1000f,0x33B1BCE9,0x87273968.toInt(),colors[8])
        canvas.drawRect(0f,537f,1000f,1000f,p)
        repeat(2800) {
            val x = random.nextFloat()*1000
            val y = random.nextFloat().pow(2)*463 + 537
            val l = random.nextFloat()*62
            val lit = abs(x-sx) < random.nextFloat()*125
            fill(if(lit) Color.argb(random.nextInt(20,126),255,221,174) else Color.argb(random.nextInt(6,42),165,193,229))
            canvas.drawRect(x,y,x+l,y+random.nextFloat()*.95f,p)
        }
        grad(680f,1000f,0x00102040,0x88101A40.toInt())
        canvas.drawRect(0f,680f,1000f,1000f,p)
        return bitmap
    }
}
