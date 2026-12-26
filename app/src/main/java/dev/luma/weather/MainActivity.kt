package dev.luma.weather

import android.app.Activity
import android.os.*
import android.graphics.Color
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import android.text.*
import android.hardware.*
import android.window.OnBackInvokedDispatcher
import org.json.JSONArray
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

class MainActivity : Activity(), SensorEventListener {
    private val pool = Executors.newScheduledThreadPool(3)
    private val prefs by lazy { getSharedPreferences("weather", MODE_PRIVATE) }
    private val sensor by lazy { getSystemService(SensorManager::class.java) }
    private lateinit var glass: Glass
    private lateinit var ui: Dashboard
    private lateinit var search: EditText
    private var pending: ScheduledFuture<*>? = null
    private var serial = 0
    private var updated = 0L
    val saved = arrayListOf<City>()
    var city = favorites.first()
    var data: Weather? = null
    var status = ""
    var results = listOf<City>()
    var message = ""
    var imperial = false
    var motion = true
    var haptics = true
    var tint = .48f
    var skyTheme = 0
    var appearance = 0
        private set
    var quality = 1

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        val list = JSONArray(prefs.getString("cities","[]")!!)
        repeat(list.length()) { saved += City.decode(list.getJSONObject(it)) }
        if (saved.isEmpty()) saved.addAll(favorites.take(3))
        city = saved.firstOrNull { it.key == prefs.getString("city","") } ?: saved.first()
        imperial = prefs.getBoolean("imperial",false)
        motion = prefs.getBoolean("motion",true)
        haptics = prefs.getBoolean("haptics",true)
        tint = prefs.getFloat("tint",.48f)
        quality = prefs.getInt("quality",1)
        skyTheme = prefs.getInt("skyTheme",0)
        glass = Glass(this)
        ui = Dashboard(this,glass)
        search = EditText(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            setHintTextColor(0xBBFFFFFF.toInt())
            background = null
            hint = "City or town"
            textSize = 17f
            typeface = resources.getFont(R.font.inter)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(0,0,0,0)
            setOnEditorActionListener { _,_,_ ->
                window.insetsController?.hide(WindowInsets.Type.ime())
                true
            }
            addTextChangedListener(object: TextWatcher {
                override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
                override fun onTextChanged(s: CharSequence?,start: Int,before: Int,count: Int) {}
                override fun afterTextChanged(s: Editable?) { find(s.toString().trim()) }
            })
        }
        val root = FrameLayout(this)
        root.addView(glass)
        root.addView(ui)
        root.addView(search, FrameLayout.LayoutParams(1,1))
        setContentView(root)
        applyAppearance(prefs.getInt("appearance",0))
        val hz = display?.supportedModes?.filter {
            it.physicalWidth == display?.mode?.physicalWidth && it.physicalHeight == display?.mode?.physicalHeight
        }?.maxOfOrNull { it.refreshRate } ?: 60f
        window.attributes = window.attributes.apply { preferredRefreshRate=hz }
        root.setOnApplyWindowInsetsListener { _,insets ->
            val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            ui.setPadding(safe.left,safe.top,safe.right,safe.bottom)
            ui.ime = insets.getInsets(WindowInsets.Type.ime()).bottom
            ui.invalidate()
            insets
        }
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { back() }
        }
        load()
    }

    private fun back() {
        if (!ui.goBack()) finish()
    }
    @Deprecated("API 31 and 32")
    override fun onBackPressed() = back()

    fun positionInput(x: Float,y: Float,w: Float,h: Float) {
        if (search.width == w.toInt() && search.height == h.toInt() && search.x == x && search.y == y) return
        search.x = x; search.y = y
        search.layoutParams = FrameLayout.LayoutParams(w.toInt(),h.toInt())
    }
    fun showInput(show: Boolean) {
        if (show) {
            search.visibility = View.VISIBLE
            search.setText("")
            search.requestFocus()
            search.post { window.insetsController?.show(WindowInsets.Type.ime()) }
        } else {
            window.insetsController?.hide(WindowInsets.Type.ime())
            search.clearFocus()
            search.visibility = View.GONE
        }
    }
    private fun find(q: String) {
        pending?.cancel(true)
        results = if (q.isBlank()) favorites else emptyList()
        message = when { q.isEmpty() -> "Popular cities"; q.length < 2 -> "Type at least two letters"; else -> "Searching…" }
        ui.resetList()
        if (q.length < 2) return
        pending = pool.schedule({
            val res = runCatching { Forecast.cities(q) }
            runOnUiThread {
                if (!isDestroyed && search.text.toString().trim() == q) {
                    results = res.getOrDefault(emptyList())
                    message = when { res.isFailure -> "Offline • check your connection"; results.isEmpty() -> "No matches"; else -> "Search results" }
                    ui.resetList()
                }
            }
        },350,TimeUnit.MILLISECONDS)
    }

    fun save() {
        val list = JSONArray()
        saved.forEach { list.put(it.encode()) }
        prefs.edit().putString("cities",list.toString()).putString("city",city.key)
            .putBoolean("imperial",imperial).putBoolean("motion",motion).putBoolean("haptics",haptics)
            .putFloat("tint",tint).putInt("skyTheme",skyTheme).putInt("quality",quality)
            .putInt("appearance",appearance).apply()
    }
    fun applyAppearance(value: Int) {
        appearance=value
        val light=value==1
        val bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if(light) bars else 0,bars)
        search.setTextColor(if(light) 0xFF101C2D.toInt() else Color.WHITE)
        search.setHintTextColor(if(light) 0xFF51647A.toInt() else 0xBBFFFFFF.toInt())
        ui.invalidate()
    }
    fun select(place: City) {
        if (saved.none { it.key == place.key }) saved.add(place)
        city = place
        save()
        load()
    }
    fun remove(place: City) {
        if (place == city) return
        saved.remove(place)
        prefs.edit().remove(place.key).apply()
        save()
        ui.resetList()
    }
    fun load() {
        val place = city
        val token = ++serial
        val raw = prefs.getString(place.key,null)
        data = raw?.let { runCatching { Forecast.parse(it) }.getOrNull() }
        status = if (data == null) "Loading forecast…" else "Refreshing…"
        updated = System.currentTimeMillis()
        ui.invalidate()
        pool.execute {
            val response = runCatching {
                val json = Forecast.load(place)
                json to Forecast.parse(json)
            }
            runOnUiThread {
                if (token != serial || isDestroyed) return@runOnUiThread
                response.onSuccess { (json,weather) ->
                    prefs.edit().putString(place.key,json).apply()
                    data = weather
                    status = ""
                }.onFailure { status = if (data == null) "Offline • tap to retry" else "Saved • ${data!!.now.formatAs("MMM d, HH:mm")}" }
                ui.invalidate()
            }
        }
    }
    override fun onResume() {
        super.onResume()
        glass.onResume()
        ui.start()
        sensor.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sensor.registerListener(this,it,SensorManager.SENSOR_DELAY_UI) }
        if (System.currentTimeMillis()-updated > 900000L) load()
    }
    override fun onPause() {
        sensor.unregisterListener(this)
        ui.stop()
        glass.onPause()
        super.onPause()
    }
    override fun onDestroy() { pool.shutdownNow(); super.onDestroy() }
    override fun onSensorChanged(event: SensorEvent) {
        if (motion) ui.tilt = ui.tilt*.85f - .15f*(event.values[0]/5f).coerceIn(-1f,1f)
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
