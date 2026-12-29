package app.elsewhere

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Typeface
import android.media.ExifInterface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * LARP Camera. The overlay is read from SimState only: it never asks for real GPS and never uses
 * the device clock. Photos always carry a small "Simulated" tag.
 */
class CameraActivity : ComponentActivity() {
    private val LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private lateinit var cfg: WmConfig
    private lateinit var previewView: PreviewView
    private lateinit var wmView: WatermarkView
    private lateinit var thirds: ThirdsView
    private lateinit var hud: TextView
    private lateinit var zoomTxt: TextView
    private lateinit var flashBtn: LinearLayout
    private lateinit var chips: LinearLayout
    private lateinit var thumb: ImageView
    private lateinit var review: FrameLayout
    private lateinit var reviewImg: ImageView
    private lateinit var saveBtn: LinearLayout
    private lateinit var shutterFlash: View
    private lateinit var focusRing: View
    private val h = Handler(Looper.getMainLooper())
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var lens = CameraSelector.LENS_FACING_BACK
    private var flashMode = 0
    private var zMin = 1f; private var zMax = 1f; private var zNow = 1f
    private var chipsFor = ""
    private var lastFile: File? = null
    private var savedFile: File? = null
    private var busy = false
    private var retried = false
    private var wxFor = ""
    private var wxAt = 0L
    private val flashLabels = arrayOf("Flash off", "Flash auto", "Flash on", "Torch")
    private val ticker = object : Runnable { override fun run() { updateHud(); refreshWeather(); h.postDelayed(this, 1000) } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = OBS; window.navigationBarColor = OBS
        cfg = WmConfig(getSharedPreferences("locara_cam", MODE_PRIVATE))
        val root = FrameLayout(this).apply { setBackgroundColor(OBS) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
        bar.addView(roundBtn("close", "Close camera") { finish() }, lp(dp(44), dp(44)))
        flashBtn = pill(flashLabels[0], "boltoff", 0) { cycleFlash() }
        bar.addView(flashBtn, lp(WRAP_CONTENT, dp(44)).apply { leftMargin = dp(10) })
        bar.addView(View(this), lp(0, 1).apply { weight = 1f })
        bar.addView(roundBtn("tune", "Watermark settings") { openWm() }, lp(dp(44), dp(44)))
        col.addView(bar, lp(MATCH_PARENT, WRAP_CONTENT))

        val vf = RatioFrame(this).apply {
            outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) } }
            clipToOutline = true; setBackgroundColor(0xFF000000.toInt())
        }
        previewView = PreviewView(this).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER }
        vf.addView(previewView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        thirds = ThirdsView(this).apply { visibility = if (cfg.grid) View.VISIBLE else View.GONE }
        vf.addView(thirds, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        wmView = WatermarkView(this, cfg)
        vf.addView(wmView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        hud = tv(10.5f, PEARL).apply { letterSpacing = .12f; setPadding(dp(10), dp(5), dp(10), dp(5)); background = grad(0x99000000.toInt(), 0x99000000.toInt(), LINE, 1000f) }
        vf.addView(hud, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { setMargins(dp(10), dp(10), 0, 0) })
        zoomTxt = tv(12f, PEARL).apply { setPadding(dp(10), dp(4), dp(10), dp(4)); background = grad(0x99000000.toInt(), 0x99000000.toInt(), LINE, 1000f); visibility = View.GONE }
        vf.addView(zoomTxt, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(10) })
        focusRing = View(this).apply { background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setStroke(dp(2), PEARL); setColor(0) }; alpha = 0f }
        vf.addView(focusRing, FrameLayout.LayoutParams(dp(64), dp(64)))
        shutterFlash = View(this).apply { setBackgroundColor(0xFFFFFFFF.toInt()); alpha = 0f }
        vf.addView(shutterFlash, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        val area = FrameLayout(this)
        area.addView(vf, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        col.addView(area, lp(MATCH_PARENT, 0).apply { weight = 1f })

        chips = LinearLayout(this).apply { gravity = Gravity.CENTER }
        col.addView(chips, lp(MATCH_PARENT, dp(46)))
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(28), dp(6), dp(28), dp(22)) }
        thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = dark(dp(12).toFloat()); contentDescription = "Last photo"; press(this)
            outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(12).toFloat()) } }
            clipToOutline = true
            setOnClickListener { val f = lastFile; if (f != null) showReview(f) else toast("No photos yet") }
        }
        row.addView(thumb, lp(dp(56), dp(56)))
        row.addView(View(this), lp(0, 1).apply { weight = 1f })
        val shutter = ShutterView(this).apply {
            contentDescription = "Take photo"; setOnClickListener { shoot() }
            setOnTouchListener { v, e -> when (e.action) { MotionEvent.ACTION_DOWN -> v.animate().scaleX(.9f).scaleY(.9f).setDuration(80).start(); MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start() }; false }
        }
        row.addView(shutter, lp(dp(84), dp(84)))
        row.addView(View(this), lp(0, 1).apply { weight = 1f })
        row.addView(roundBtn("flip", "Switch camera") { lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK; flashMode = 0; bind() }, lp(dp(56), dp(56)))
        col.addView(row, lp(MATCH_PARENT, WRAP_CONTENT))
        root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        review = FrameLayout(this).apply { setBackgroundColor(OBS); visibility = View.GONE; isClickable = true }
        reviewImg = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        review.addView(reviewImg, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { setMargins(0, dp(24), 0, dp(110)) })
        val acts = LinearLayout(this).apply { setPadding(dp(12), 0, dp(12), dp(24)) }
        acts.addView(pill("Retake", "close", 1) { review.visibility = View.GONE }, rowLp(52))
        saveBtn = pill("Save", "download", 2) { saveCurrent() }
        acts.addView(saveBtn, rowLp(52))
        acts.addView(pill("Share", "share", 0) { shareCurrent() }, rowLp(52))
        review.addView(acts, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        root.addView(review, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        val sg = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean { camera?.cameraControl?.setZoomRatio((zNow * d.scaleFactor).coerceIn(zMin, zMax)); return true }
        })
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean { focusAt(e.x, e.y); return true }
        })
        @Suppress("ClickableViewAccessibility")
        previewView.setOnTouchListener { _, e -> sg.onTouchEvent(e); if (!sg.isInProgress) gd.onTouchEvent(e); true }

        if (SimState.active) updateHud() else { updateHud(); toast("Real Location Mode: photos won't get a place or time overlay.") }
        val need = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (need.isEmpty()) startCamera() else requestPermissions(need.toTypedArray(), 10)
    }

    override fun onResume() { super.onResume(); h.post(ticker) }
    override fun onPause() { h.removeCallbacks(ticker); super.onPause() }

    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (review.visibility == View.VISIBLE) review.visibility = View.GONE else super.onBackPressed() }

    override fun onRequestPermissionsResult(rc: Int, p: Array<String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        if (rc == 10) { if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera() else { toast("Camera permission is needed for the LARP Camera."); finish() } }
    }

    private fun updateHud() {
        val on = SimState.active
        hud.text = if (on) "●  SIMULATION MODE" else "○  REAL MODE · NO OVERLAY"
        hud.setTextColor(if (on) PEARL else TITAN)
    }

    /** Weather for the simulated place, from Open-Meteo. Skipped when a custom clock is set, since it would not match. */
    private fun refreshWeather() {
        if (!SimState.active || SimState.customClock || !cfg.weather) { Watermark.weather = ""; return }
        val la = SimState.lat; val lo = SimState.lon
        val key = String.format("%.2f,%.2f", la, lo)
        val now = System.currentTimeMillis()
        if (key == wxFor && now - wxAt < 10 * 60 * 1000L) return
        wxFor = key; wxAt = now
        Thread {
            try {
                val c = URL("https://api.open-meteo.com/v1/forecast?latitude=$la&longitude=$lo&current=temperature_2m,weather_code").openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val cur = JSONObject(c.inputStream.bufferedReader().readText()).getJSONObject("current")
                val code = cur.getInt("weather_code")
                val d = when (code) { 0 -> "Clear sky"; 1, 2 -> "Mostly clear"; 3 -> "Overcast"; 45, 48 -> "Fog"; in 51..57 -> "Drizzle"; in 61..67 -> "Rain"; in 71..77 -> "Snow"; in 80..82 -> "Showers"; 85, 86 -> "Snow showers"; in 95..99 -> "Thunderstorm"; else -> "Cloudy" }
                Watermark.weather = Math.round(cur.getDouble("temperature_2m")).toString() + "°C  ·  " + d
            } catch (e: Exception) { wxAt = now - 8 * 60 * 1000L }
        }.start()
    }

    private fun startCamera() {
        val f = ProcessCameraProvider.getInstance(this)
        f.addListener({ provider = f.get(); bind() }, ContextCompat.getMainExecutor(this))
    }

    private fun bind() {
        val p = provider ?: return
        val pv = Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val ic = ImageCapture.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
        try {
            p.unbindAll()
            val cam = p.bindToLifecycle(this, CameraSelector.Builder().requireLensFacing(lens).build(), pv, ic)
            camera = cam; imageCapture = ic
            cam.cameraInfo.zoomState.observe(this) { zs -> zMin = zs.minZoomRatio; zMax = zs.maxZoomRatio; zNow = zs.zoomRatio; buildChips(); updateChips() }
            applyFlash()
        } catch (e: Exception) {
            toast("That camera isn't available.")
            lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
            if (!retried) { retried = true; bind() }
        }
    }

    private fun cycleFlash() {
        val cam = camera ?: return
        if (!cam.cameraInfo.hasFlashUnit()) { toast("This camera has no flash."); return }
        flashMode = (flashMode + 1) % 4; applyFlash()
    }

    private fun applyFlash() {
        val cam = camera ?: return
        imageCapture?.flashMode = when (flashMode) { 1 -> ImageCapture.FLASH_MODE_AUTO; 2 -> ImageCapture.FLASH_MODE_ON; else -> ImageCapture.FLASH_MODE_OFF }
        cam.cameraControl.enableTorch(flashMode == 3 && cam.cameraInfo.hasFlashUnit())
        (flashBtn.getChildAt(0) as ImageView).setImageDrawable(IconDrawable(if (flashMode == 0) "boltoff" else "bolt", PEARL))
        setLabel(flashBtn, flashLabels[flashMode])
    }

    private fun fmtZoom(z: Float) = if (z < 1f || Math.abs(z - Math.round(z)) > .05f) String.format("%.1f×", z) else "${Math.round(z)}×"

    private fun buildChips() {
        val key = "$zMin-$zMax"
        if (key == chipsFor) return
        chipsFor = key; chips.removeAllViews()
        val vals = (listOf(zMin) + listOf(1f, 2f, 3f, 5f, 10f)).filter { it >= zMin - .01f && it <= zMax + .01f }.distinct()
        vals.forEach { z ->
            chips.addView(tv(13f, SILVER).apply {
                text = fmtZoom(z); gravity = Gravity.CENTER; tag = z; press(this); contentDescription = "Zoom " + fmtZoom(z)
                setOnClickListener { camera?.cameraControl?.setZoomRatio(z) }
            }, lp(dp(54), dp(36)).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
    }

    private fun updateChips() {
        for (i in 0 until chips.childCount) {
            val v = chips.getChildAt(i) as TextView; val z = v.tag as Float
            val on = Math.abs(z - zNow) < .05f
            v.setTextColor(if (on) 0xFF0B0B0D.toInt() else SILVER); v.background = if (on) silverBg() else dark()
        }
        zoomTxt.visibility = if (Math.abs(zNow - 1f) < .05f) View.GONE else View.VISIBLE
        zoomTxt.text = fmtZoom(zNow)
    }

    private fun focusAt(x: Float, y: Float) {
        val cam = camera ?: return
        try { cam.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(previewView.meteringPointFactory.createPoint(x, y)).build()) } catch (e: Exception) {}
        focusRing.x = x - dp(32); focusRing.y = y - dp(32); focusRing.alpha = 1f; focusRing.scaleX = 1.3f; focusRing.scaleY = 1.3f
        focusRing.animate().scaleX(1f).scaleY(1f).setDuration(180).withEndAction { focusRing.animate().alpha(0f).setStartDelay(600).setDuration(300).start() }.start()
    }

    private fun shoot() {
        val ic = imageCapture ?: return
        if (busy) return
        busy = true
        val snap = if (SimState.active) Watermark.snapshot() else null
        val front = lens == CameraSelector.LENS_FACING_FRONT
        shutterFlash.alpha = .85f; shutterFlash.animate().alpha(0f).setDuration(220).start()
        ic.takePicture(ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rot = image.imageInfo.rotationDegrees
                val raw = try { image.toBitmap() } catch (e: Exception) { null }
                image.close()
                if (raw == null) { busy = false; toast("Couldn't process the photo."); return }
                Thread {
                    val f = try { process(raw, rot, front, snap) } catch (e: Exception) { null }
                    runOnUiThread { busy = false; if (f == null) toast("Couldn't process the photo.") else { lastFile = f; savedFile = null; setThumb(f); showReview(f) } }
                }.start()
            }
            override fun onError(exception: ImageCaptureException) { busy = false; toast("Capture failed. Try again.") }
        })
    }

    /** Rotates, mirrors selfies to match the preview, burns in the overlay and writes a JPEG. */
    private fun process(raw: Bitmap, rot: Int, front: Boolean, snap: Snap?): File {
        val m = Matrix(); m.postRotate(rot.toFloat()); if (front) m.postScale(-1f, 1f)
        val turned = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        val bmp = if (turned.isMutable) turned else turned.copy(Bitmap.Config.ARGB_8888, true)
        if (snap != null) Watermark.draw(Canvas(bmp), bmp.width.toFloat(), bmp.height.toFloat(), cfg, snap)
        val dir = File(cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 24 * 3600 * 1000L) it.delete() }
        val f = File(dir, "LOCARA_" + System.currentTimeMillis() + ".jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        try {
            ExifInterface(f.absolutePath).apply {
                setAttribute(ExifInterface.TAG_SOFTWARE, "Locara")
                setAttribute(ExifInterface.TAG_USER_COMMENT, if (snap != null) "Simulated place and time overlay (Locara). Not verified." else "Taken with the Locara camera.")
                saveAttributes()
            }
        } catch (e: Exception) {}
        raw.recycle(); if (turned !== bmp) turned.recycle(); bmp.recycle()
        return f
    }

    private fun decode(f: File, sample: Int) = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    private fun setThumb(f: File) { thumb.setImageBitmap(decode(f, 16)) }

    private fun showReview(f: File) {
        reviewImg.setImageBitmap(decode(f, 2))
        setLabel(saveBtn, if (savedFile == f) "Saved ✓" else "Save")
        review.visibility = View.VISIBLE
    }

    private fun saveCurrent() {
        val f = lastFile ?: return
        if (savedFile == f) { toast("Already saved to Pictures/Locara."); return }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 11); toast("Allow storage access, then tap Save again."); return
        }
        try {
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, f.name); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Locara"); put(MediaStore.Images.Media.IS_PENDING, 1) }
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: throw Exception("insert failed")
            contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            if (Build.VERSION.SDK_INT >= 29) { v.clear(); v.put(MediaStore.Images.Media.IS_PENDING, 0); contentResolver.update(uri, v, null, null) }
            savedFile = f; setLabel(saveBtn, "Saved ✓"); toast("Saved to Pictures/Locara")
        } catch (e: Exception) { toast("Couldn't save the photo.") }
    }

    private fun shareCurrent() {
        val f = lastFile ?: return
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TEXT, "Simulated with Locara").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Share photo"))
        } catch (e: Exception) { toast("Couldn't share the photo.") }
    }

    private fun openWm() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(20), dp(18), dp(20), dp(18)) }
        val d = sheet(box)
        fun changed() { cfg.save(); wmView.invalidate(); thirds.visibility = if (cfg.grid) View.VISIBLE else View.GONE }
        fun sw(label: String, on: Boolean, f: (Boolean) -> Unit) = Switch(this).apply {
            text = label; setTextColor(SILVER); isChecked = on; setPadding(0, dp(10), 0, 0); setOnCheckedChangeListener { _, c -> f(c); changed() }
        }
        box.addView(tv(20f, PEARL).apply { typeface = LIGHT; text = "Watermark" })
        box.addView(head("Style"))
        box.addView(seg(listOf("Classic", "Minimal", "Stamp"), cfg.style) { cfg.style = it; changed() })
        box.addView(head("Position"))
        box.addView(seg(listOf("TL", "TR", "BL", "BR", "Bottom"), -1) { when (it) { 0 -> { cfg.x = 0f; cfg.y = 0f }; 1 -> { cfg.x = 1f; cfg.y = 0f }; 2 -> { cfg.x = 0f; cfg.y = 1f }; 3 -> { cfg.x = 1f; cfg.y = 1f }; else -> { cfg.x = .5f; cfg.y = 1f } }; changed() })
        box.addView(head("Size"))
        box.addView(seg(listOf("Small", "Medium", "Large"), cfg.size) { cfg.size = it; changed() })
        box.addView(head("Colour"))
        box.addView(seg(listOf("Pearl", "Silver", "Gold"), cfg.color) { cfg.color = it; changed() })
        box.addView(head("Opacity"))
        box.addView(SeekBar(this).apply {
            max = 70; progress = cfg.opacity - 30
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { cfg.opacity = p + 30; wmView.invalidate() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { cfg.save() }
            })
        })
        box.addView(head("Show"))
        box.addView(sw("Place name", cfg.name) { cfg.name = it })
        box.addView(sw("Coordinates", cfg.coords) { cfg.coords = it })
        box.addView(sw("Date and time", cfg.time) { cfg.time = it })
        box.addView(sw("Weather at the place", cfg.weather) { cfg.weather = it })
        box.addView(sw("Grid lines", cfg.grid) { cfg.grid = it })
        box.addView(tv(11.5f, TITAN).apply { setPadding(0, dp(16), 0, 0); text = "Drag the watermark on the viewfinder to place it anywhere. Place and time come from Locara's simulation. The small “Simulated” tag always stays on photos, and each file's metadata says it was simulated." })
        d.show()
    }
}
