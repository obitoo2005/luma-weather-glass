package dev.luma.weather

import android.graphics.*
import android.view.*
import android.os.SystemClock
import android.content.Intent
import android.net.Uri
import kotlin.math.*

class Dashboard(private val app: MainActivity, private val glass: Glass) : View(app) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val symbols = Symbols()
    private val fonts = (2..7).associateWith { Typeface.create(resources.getFont(R.font.inter),it*100,false) }
    private val light get() = app.appearance==1
    private val white get() = if(light) 0xFF101D31.toInt() else Color.WHITE
    private val soft get() = if(light) 0xFF40546A.toInt() else 0xDDEDF5FF.toInt()
    private val ice get() = if(light) 0xFF0869A8.toInt() else 0xFFAEEBFF.toInt()
    private val gold get() = if(light) 0xFFAF5200.toInt() else 0xFFFFDA8B.toInt()
    private val divider get() = if(light) 0x32273B5C else 0x42FFFFFF
    private lateinit var c: Canvas
    private val panes = ArrayList<Pane>()
    private data class Target(val id: String,val bounds: RectF,val action: ()->Unit)
    private val targets = ArrayList<Target>()
    private var s = 1f
    private var ox = 0f
    private var oy = 0f
    private var h = 790f
    private var lastLayout = ""
    var ime = 0
    var tilt = 0f
    private var page = 0
    private var tab = 0f
    private var tabSpeed = 0f
    private var previous = 0
    private var day = 0
    private var hour = 0
    private var scroll = 0f
    private var listOffset = 0f
    private var maxList = 0f
    private var lift = 0f
    private var expanded = false
    private var velocity = 0f
    private var lastTime = 0L
    private var active = false
    private var down: Target? = null
    private var pressed = ""
    private var force = 0f
    private var fx = -400f
    private var fy = -400f
    private var dx = 0f
    private var dy = 0f
    private var start = 0f
    private var startLift = 0f
    private var tracker: VelocityTracker? = null
    private var glide = 0f
    private var wetPress = 0f
    private val indicator = mutableMapOf<String,Float>()
    private var easing = 1f
    private var moving = false
    private var drag = ""
    private var originTime = SystemClock.uptimeMillis()
    private val panel get() = h-371f-lift
    private val travel get() = h-498f

    fun resetList() { listOffset=0f;invalidate() }
    fun start() { active=true; invalidate() }
    fun stop() { active=false; removeCallbacks(refresh) }
    private val refresh = Runnable { if(active) invalidate() }

    private fun navigate(to: Int) {
        glide=0f
        if (page==4 || to==4) app.showInput(to==4)
        if (to>=3 && page<3) previous=page
        if (to==0 && page!=0) { expanded=false; lift=0f; velocity=0f }
        page=to
        listOffset=0f
        invalidate()
    }
    fun goBack(): Boolean {
        when {
            page>=3 -> navigate(previous)
            page!=0 -> navigate(0)
            expanded -> { expanded=false;invalidate() }
            else -> return false
        }
        return true
    }

    private fun text(str: String,x: Float,y: Float,size: Float,weight: Int=5,color: Int=white,
                     center: Boolean=false,limit: Float=390f) {
        p.style=Paint.Style.FILL
        p.typeface=fonts[weight]
        p.color=color
        p.textSize=size
        p.textAlign=if(center) Paint.Align.CENTER else Paint.Align.LEFT
        p.letterSpacing=if(size>60) -.075f else if(size>18) -.035f else -.012f
        if(!light) p.setShadowLayer(3.5f,0f,1f,0x39071736)
        var t=str
        if(p.measureText(t)>limit) {
            val count=p.breakText(t,true,max(1f,limit-p.measureText("…")),null)
            t=str.take(count)+"…"
        }
        c.drawText(t,x,y-(p.ascent()+p.descent())/2,p)
        p.clearShadowLayer()
    }
    private fun box(x: Float,y: Float,w: Float,height: Float,r: Float,color: Int) {
        p.style=Paint.Style.FILL;p.color=color
        c.drawRoundRect(x,y,x+w,y+height,r,r,p)
    }
    private fun rule(x: Float,y: Float,w: Float) = box(x,y,w,.72f,.36f,divider)
    private fun icon(name: String,x: Float,y: Float,size: Float,col: Int=white) = symbols.draw(c,name,x,y,size,col)
    private fun hit(id: String,x: Float,y: Float,w: Float,height: Float,action: ()->Unit) {
        targets.add(Target(id,RectF(x,y,x+w,y+height),action))
    }
    private fun pane(id: String,x: Float,y: Float,w: Float,height: Float,r: Float=29f,highlight: Float=0f) {
        val f=if(id==pressed) force else if(fx in x..x+w && fy in y..y+height) wetPress else 0f
        val d=if(w<100) f*2 else f*1.3f
        panes.add(Pane(x-d,y-d,w+2*d,height+2*d,r+d,f,highlight))
    }
    private fun circle(name: String,x: Float,y: Float,action: ()->Unit) {
        pane(name,x-23,y-23,46f,46f,23f)
        icon(name,x,y,22f)
        hit(name,x-26,y-26,52f,52f,action)
    }
    private fun deg(i: Int) = "${degree(i,app.imperial)}°"
    private fun wind(i: Int) = if(app.imperial) "${(i*.62137).roundToInt()} mph" else "$i km/h"
    private fun time(i: Int) = if(i==0) "Now" else app.data!!.hours[i].time.formatAs("ha").lowercase()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        c=canvas
        val ww=(width-paddingLeft-paddingRight).toFloat()
        val hh=(height-paddingTop-paddingBottom).toFloat()
        if(ww<=0 || hh<=0) return
        s=min(ww/390f,hh/700f)
        h=min(hh/s,922f)
        ox=paddingLeft+(ww-390*s)/2
        oy=paddingTop+(hh-h*s)/2
        val layout="$ox $oy $s $h"
        if (lastLayout != layout) {
            android.util.Log.d("LumaLayout",layout)
            lastLayout=layout
        }
        val now=SystemClock.uptimeMillis()
        val dt=((now-lastTime)*.001f).coerceIn(.001f,.033f)
        lastTime=now
        val targetTab=(if(page<3) page else previous).toFloat()
        val targetLift=if(expanded) travel else 0f
        moving=false
        easing=if(app.motion) 1f-exp(-17f*dt) else 1f
        // Substeps keep spring travel nearly identical on 60, 90 and 120 Hz displays.
        val steps=ceil(dt*240f).toInt()
        val delta=dt/steps
        repeat(steps) {
            tabSpeed+=((targetTab-tab)*475f-32f*tabSpeed)*delta
            tab+=tabSpeed*delta
            if(drag!="lift") {
                velocity+=((targetLift-lift)*400f-34f*velocity)*delta
                lift+=velocity*delta
            }
        }
        if(app.motion && abs(glide)>2f && down==null) {
            val distance=glide*dt
            if(page==0) scroll=(scroll+distance).coerceIn(0f,18*56f)
            else listOffset=(listOffset+distance).coerceIn(0f,maxList)
            glide*=exp(-5.4f*dt)
            moving=true
        }
        force+=((if(down!=null) 1f else 0f)-force)*(1f-exp(-21f*dt))
        wetPress=if(app.motion) force else 0f
        if(!app.motion) {
            tab=targetTab
            if(drag!="lift") lift=targetLift
            force=0f
        }
        panes.clear();targets.clear()
        c.save()
        c.translate(ox,oy);c.scale(s,s)
        if(page<3) {
            header()
            when (page) {
                0 -> today()
                1 -> week()
                2 -> cities(false)
            }
            nav()
        } else when(page) {
            3 -> settings()
            4 -> cities(true)
            5 -> details()
        }
        c.restore()
        val weather=app.data
        val mode=if(app.appearance>0) app.appearance+3 else when(app.skyTheme) {
            1 -> 3
            2 -> 0
            3 -> 1
            else -> when {
                weather==null -> 0
                !weather.light -> 1
                weather.code >= 45 -> 2
                weather.now.hour in 8..15 -> 3
                else -> 0
            }
        }
        val wet=if(app.appearance==0 && weather!=null && (weather.code in 51..67 || weather.code in 80..82 || weather.code>=95)) 1f else 0f
        glass.show(Frame(panes.toList(),s,ox,oy,mode,if(app.motion) (now-originTime)/1000f else 0f,
            if(app.motion) tilt else 0f,fx,fy,app.tint,app.quality,wet))
        removeCallbacks(refresh)
        if(active && app.motion) {
            if(moving || down!=null || force>.01f || abs(tab-targetTab)>.003f || abs(lift-targetLift)>.25f || abs(velocity)>2 || abs(tabSpeed)>.02f)
                postInvalidateOnAnimation()
            else postDelayed(refresh, when(app.quality){0->90L;1->32L;else->15L})
        }
    }

    private fun header() {
        val city=app.city.name
        icon("pin",36f,36f,22f)
        text(city,54f,36f,25f,6,limit=206f)
        icon("down",min(260f,54f+p.measureText(city))+16f,37f,15f,soft)
        hit("cities",12f,8f,279f,50f) {navigate(2)}
        circle("settings",347f,37f) {navigate(3)}
        val stamp=app.data?.now?.formatAs("EEEE, MMM d  ·  HH:mm") ?: ""
        text(app.status.ifBlank { stamp },28f,69f,14f,5,soft)
        hit("refresh",16f,58f,276f,34f) {app.load()}
    }
    private fun nav() {
        val y=h-76
        val contact = if(pressed=="search" || pressed.startsWith("tab")) force else 0f
        panes.add(Pane(18f,y,276f,66f,33f,contact,join=max(contact,min(1f,abs(tabSpeed)*.19f))))
        val stretch=min(9f,abs(tabSpeed)*1.3f)
        pane("selected",24f+88f*tab-stretch,y+6,88f+2*stretch,54f,27f,1f)
        val names=listOf("Today","Week","Places")
        listOf("cloud","calendar","pin").forEachIndexed { i,name ->
            val x=68f+88*i
            val col=if(i==page) white else soft
            icon(name,x,y+23,23f,col)
            text(names[i],x,y+46,11.5f,6,col,true)
            hit("tab$i",x-44,y,88f,66f) { navigate(i) }
        }
        icon("search",339f,y+33,26f)
        hit("search",303f,y,71f,66f) {navigate(4)}
    }
    private fun empty() {
        pane("retry",18f,175f,354f,130f)
        text(app.status,195f,225f,19f,6,white,true)
        text("Try another city in Search",195f,262f,14f,5,soft,true)
        hit("retry",18f,175f,354f,130f) {app.load()}
    }
    private fun today() {
        val w=app.data ?: return empty()
        val today=w.days.first()
        val y=panel
        if(y>268) {
            val size=if(w.temp< -9 || degree(w.temp,app.imperial)>99) 85f else 104f
            text(deg(w.temp),22f,149f,size,3)
            icon(symbol(w.code,w.light),42f,217f,32f)
            text(label(w.code,w.light),66f,217f,23f,6)
            text("H ${deg(today.high)}   L ${deg(today.low)}    ·    Feels like ${deg(w.feels)}",29f,251f,14.5f,5)
            hit("unit",18f,96f,197f,105f) {app.imperial=!app.imperial;app.save()}
        }
        pane("forecast",18f,y,354f,171f)
        box(173f,y+9,44f,4f,2f,if(light) 0x66506786 else 0x88FFFFFF.toInt())
        icon("clock",45f,y+34,17f,soft)
        text("Hourly forecast",61f,y+34,15f,6)
        text(if(expanded) "Less" else "More",321f,y+34,13f,5,soft,true)
        icon("down",348f,y+34,15f,soft)
        hit("forecast",18f,y-6,354f,62f) {expanded=!expanded}
        rule(37f,y+53,316f)
        c.save();c.clipRect(27f,y+54,363f,y+167)
        for(i in 0..23) {
            val x=55f+i*56f-scroll
            if(x<0 || x>390) continue
            val item=w.hours[i]
            val selected=hour==i
            if(selected) box(x-24,y+60,48f,102f,23f,divider)
            text(time(i),x,y+79,12.5f,6,if(selected) white else soft,true)
            icon(symbol(if(i==0) w.code else item.code,item.day),x,y+110,27f)
            text(deg(if(i==0) w.temp else item.temp),x,y+142,17f,6,white,true)
            hit("hour$i",max(27f,x-28),y+54,min(363f,x+28)-max(27f,x-28),111f) {hour=i;expanded=true}
        }
        c.restore()
        val sy=y+184
        pane("summary",18f,sy,354f,96f)
        listOf("wind","drop","umbrella").forEachIndexed { i,name ->
            val x=77f+118*i
            icon(name,x,sy+19,20f,if(i==2) gold else ice)
            text(listOf(wind(w.wind),"${w.humidity}%","${w.hours[0].rain}%")[i],x,sy+47,18f,6,white,true)
            text(listOf("Wind","Humidity","Rain chance")[i],x,sy+72,12f,5,soft,true)
            if(i>0) box(x-59,sy+20,1f,56f,.5f,divider)
        }
        hit("summary",18f,sy,354f,96f) {expanded=!expanded}
        if(lift>travel*.92f) {
            val top=sy+109f
            val a=w.hours[hour]
            val tall=h-91-top
            pane("detail",18f,top,354f,tall)
            text(a.time.formatAs("HH:mm")+"   "+label(a.code,a.day),40f,top+31,17f,6)
            text(deg(a.temp),306f,top+31,22f,6,white,true)
            icon(symbol(a.code,a.day),342f,top+31,26f)
            rule(38f,top+56,314f)
            val rows=listOf("Rain at "+a.time.formatAs("HH:mm") to "${a.rain}%", "Sunrise / sunset" to "${today.rise}  /  ${today.set}",
                "UV index" to today.uv.toString(),"Pressure" to "${w.pressure} hPa")
            rows.forEachIndexed { i, pair ->
                val row=top+59+(tall-67)*(i+.5f)/4
                text(pair.first,40f,row,14f,5,soft)
                text(pair.second,293f,row,14f,6,white,true)
            }
        }
    }
    private fun week() {
        val w=app.data ?: return empty()
        val y=130f
        val rows=(h-y-104)/7
        text("7-day forecast",28f,104f,19f,6)
        pane("week",18f,y,354f,7*rows)
        val lo=w.days.minOf { it.low }
        val range=(w.days.maxOf { it.high }-lo).coerceAtLeast(1)
        w.days.forEachIndexed { i,d ->
            val cy=y+rows*(i+.5f)
            val dt=d.date.atStartOfDay()
            text(if(i==0) "Today" else dt.formatAs("EEE"),37f,cy-9,16f,6)
            text(dt.formatAs("MMM d"),37f,cy+12,12f,5,soft)
            icon(symbol(d.code),126f,cy-6,26f)
            text("${d.rain}%",126f,cy+16,11f,6,ice,true)
            text(deg(d.low),183f,cy,15f,5,soft,true)
            box(207f,cy-2.5f,78f,5f,3f,divider)
            val begin=207f+76*(d.low-lo)/range
            val end=209f+76*(d.high-lo)/range
            p.shader=LinearGradient(207f,0f,285f,0f,ice,gold,Shader.TileMode.CLAMP)
            box(begin,cy-2.5f,end-begin,5f,3f,white)
            p.shader=null
            text(deg(d.high),311f,cy,16f,6,white,true)
            icon("right",349f,cy,14f,soft)
            if(i>0) rule(38f,y+rows*i,314f)
            hit("day$i",18f,y+rows*i,354f,rows) {day=i;navigate(5)}
        }
    }

    private fun details() {
        val d=app.data?.days?.getOrNull(day) ?: return empty()
        circle("left",42f,37f){goBack()}
        text(d.date.atStartOfDay().formatAs("EEEE, MMM d"),195f,37f,20f,6,white,true)
        icon(symbol(d.code),195f,144f,87f)
        text(label(d.code),195f,225f,30f,6,white,true)
        text("High ${deg(d.high)}     Low ${deg(d.low)}",195f,270f,18f,5,white,true)
        pane("daily",18f,325f,354f,308f)
        listOf("Chance of rain" to "${d.rain}%","Maximum wind" to wind(d.wind),"UV index" to d.uv.toString(),
            "Sunrise" to d.rise,"Sunset" to d.set).forEachIndexed { i,pair ->
            val y=359f+60*i
            text(pair.first,42f,y,16f,5,soft)
            text(pair.second,300f,y,17f,6,white,true)
            if(i!=4) rule(40f,y+30,310f)
        }
    }

    private fun cities(search: Boolean) {
        val items=if(search) app.results else app.saved
        val top=if(search) 132f else 163f
        if(search) {
            pane("input",18f,14f,293f,48f,24f)
            icon("search",44f,38f,20f)
            app.positionInput(ox+65*s,oy+14*s,230*s,48*s)
            circle("close",348f,38f) {goBack()}
            text(app.message,27f,99f,17f,6,limit=340f)
        } else {
            text("Saved places",27f,119f,25f,6)
            hit("add",257f,95f,112f,46f){ navigate(4) }
            text("+ Add city",320f,119f,15f,6,white,true)
        }
        val bottom=if(search) min(h-18,(height-ime-oy)/s-10) else h-92
        val available=max(62f,bottom-top)
        val height=min(available,items.size*71f+12)
        maxList=max(0f,items.size*71f+12-height)
        listOffset=listOffset.coerceIn(0f,maxList)
        if(items.isEmpty()) return
        pane("list",18f,top,354f,height)
        c.save()
        c.clipRect(26f,top+5,364f,top+height-5)
        items.forEachIndexed { i,city ->
            val y=top+41.5f+i*71-listOffset
            if(y<top-36 || y>top+height+36) return@forEachIndexed
            val chosen=city.key==app.city.key
            if(chosen) icon("check",48f,y,19f,ice) else icon("pin",48f,y,19f,soft)
            text(city.name,72f,y-10,17f,6,white,limit=221f)
            text(city.region,72f,y+13,13f,5,soft,limit=225f)
            if(i>0) rule(41f,y-35,302f)
            val low=max(top,y-35)
            val size=min(top+height,y+35)-low
            hit("place$i",24f,low,338f,size) {
                if(city.key!=app.city.key) app.select(city)
                hour=0;scroll=0f;navigate(0)
            }
            if(!search && !chosen) {
                icon("close",338f,y,16f,soft)
                hit("remove$i",313f,low,49f,size) {app.remove(city)}
            } else if(chosen && app.data!=null) text(deg(app.data!!.temp),332f,y,19f,6,white,true)
            else icon("right",338f,y,16f,soft)
        }
        c.restore()
    }

    private fun settings() {
        circle("left",42f,37f) {goBack()}
        text("Appearance",195f,37f,23f,6,white,true)
        fun options(y: Float, title: String, opts: List<String>, selected: Int, pick: (Int)->Unit) {
            text(title,29f,y,15f,6)
            pane(title,18f,y+22,354f,54f,27f)
            val w=344f/opts.size
            val old=indicator[title] ?: selected.toFloat()
            val pos=old+(selected-old)*easing
            indicator[title]=pos
            val extra=min(8f,abs(selected-pos)*6)
            if(extra>.04f) moving=true
            pane("choice",23f+pos*w-extra,y+27,w+2*extra,44f,22f,1f)
            opts.forEachIndexed { i,name ->
                val x=23f+w*i
                text(name,x+w/2,y+49,14f,6,if(i==selected) white else soft,true)
                hit(title+i,x,y+22,w,54f) {pick(i);app.save()}
            }
        }
        options(76f,"Theme",listOf("Scenic","White","Black","Gradient"),app.appearance) { app.applyAppearance(it) }
        options(158f,"Scenic sky",listOf("Auto","Day","Dusk","Night"),app.skyTheme) {
            app.skyTheme=it
            app.applyAppearance(0)
        }
        options(240f,"Temperature and wind",listOf("°C  ·  km/h","°F  ·  mph"),if(app.imperial) 1 else 0){app.imperial=it==1}
        options(322f,"Glass quality",listOf("Eco","Balanced","Ultra"),app.quality){app.quality=it}
        pane("sliders",18f,410f,354f,196f)
        text("Glass tint",41f,433f,16f,6)
        text("${(100*app.tint).roundToInt()}%",323f,433f,14f,5,soft,true)
        box(44f,462f,302f,5f,3f,divider)
        box(44f,462f,302f*app.tint,5f,3f,ice)
        val knob=44f+302*app.tint
        pane("tint",knob-16,449f,32f,32f,16f,1f)
        box(knob-8,457f,16f,16f,8f,white)
        hit("tint",25f,441f,340f,42f){}
        fun toggle(name: String,cy: Float,value: Boolean,change: ()->Unit) {
            rule(41f,cy-29,308f)
            text(name,41f,cy,16f,5)
            box(299f,cy-14,50f,28f,14f,if(value) 0xFF45CA9B.toInt() else divider)
            val end=if(value) 324f else 302f
            val origin=indicator[name] ?: end
            val pos=origin+(end-origin)*easing
            indicator[name]=pos
            if(abs(pos-end)>.1f) moving=true
            box(pos,cy-11,22f,22f,11f,Color.WHITE)
            hit(name,28f,cy-27,328f,54f){change();app.save()}
        }
        toggle("Motion and tilt",517f,app.motion){app.motion=!app.motion}
        toggle("Haptic feedback",573f,app.haptics){app.haptics=!app.haptics}
        text("Luma Weather   ·   1.0",195f,632f,14f,6,white,true)
        text("Weather and city data by Open-Meteo ↗",195f,660f,13f,5,soft,true)
        hit("credits",34f,642f,322f,40f) {
            runCatching { app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/"))) }
        }
    }

    private fun pulse() {
        if(app.haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        fx=(event.x-ox)/s; fy=(event.y-oy)/s
        val mx=fx-dx;val my=fy-dy
        if(event.actionMasked==MotionEvent.ACTION_DOWN) {
            tracker?.recycle()
            tracker=VelocityTracker.obtain()
            glide=0f
        }
        tracker?.addMovement(event)
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dx=fx; dy=fy; drag=""
                down=targets.lastOrNull { it.bounds.contains(fx,fy) }
                pressed=down?.id ?: ""
                start=if(page==0) scroll else listOffset
                startLift=lift
                if(pressed=="tint") {drag="tint";app.tint=((fx-44)/302).coerceIn(0f,1f)}
            }
            MotionEvent.ACTION_MOVE -> {
                if(drag=="" && hypot(mx,my)>7) {
                    drag=when {
                        page==0 && abs(my)>abs(mx) && dy>95 && dy<h-85 -> "lift"
                        page==0 && pressed.startsWith("hour") -> "hours"
                        page==2 || page==4 -> "list"
                        else -> "ignore"
                    }
                }
                when(drag) {
                    "tint" -> app.tint=((fx-44)/302).coerceIn(0f,1f)
                    "hours" -> scroll=(start-mx).coerceIn(0f,18*56f)
                    "list" -> listOffset=(start-my).coerceIn(0f,maxList)
                    "lift" -> {velocity=0f;lift=(startLift-my).coerceIn(0f,travel)}
                }
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                if(event.actionMasked==MotionEvent.ACTION_UP) {
                    tracker?.computeCurrentVelocity(1000,3000*s)
                    val vy=(tracker?.yVelocity ?: 0f)/s
                    when(drag) {
                        "hours" -> glide=-(tracker?.xVelocity ?: 0f)/s
                        "list" -> glide=-vy
                        "" -> down?.let { if(it.bounds.contains(fx,fy)){pulse();it.action()} }
                        "lift" -> {
                            expanded=when {
                                abs(vy)>300 -> vy<0
                                abs(my)>40 -> my<0
                                else -> lift>travel/2
                            }
                            velocity=(-vy).coerceIn(-1100f,1100f)
                            pulse()
                        }
                        "tint" -> app.save()
                    }
                }
                tracker?.recycle();tracker=null
                down=null;drag=""
            }
        }
        invalidate()
        return true
    }
}
