package com.drazad.kamera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.MediaStore
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GarisGrid(c: Context) : View(c) {
    private val p = Paint().apply { color = 0x88FFFFFF.toInt(); strokeWidth = 2f }
    override fun onDraw(cv: Canvas) {
        for (i in 1..2) {
            cv.drawLine(width * i / 3f, 0f, width * i / 3f, height.toFloat(), p)
            cv.drawLine(0f, height * i / 3f, width.toFloat(), height * i / 3f, p)
        }
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var grid: GarisGrid
    private lateinit var shutter: View
    private lateinit var focusRing: View
    private lateinit var countText: TextView
    private lateinit var recText: TextView
    private lateinit var zoomText: TextView
    private lateinit var flashBtn: TextView
    private lateinit var timerBtn: TextView
    private lateinit var stabilBtn: TextView
    private lateinit var modePhoto: TextView
    private lateinit var modeVideo: TextView
    private lateinit var expoBar: SeekBar
    private lateinit var extScroll: HorizontalScrollView
    private val filterChips = mutableListOf<TextView>()
    private val extChips = mutableListOf<TextView>()

    private var camera: androidx.camera.core.Camera? = null
    private var provider: ProcessCameraProvider? = null
    private var extMgr: ExtensionsManager? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var lastUri: Uri? = null
    private var lens = CameraSelector.LENS_FACING_BACK
    private var flash = 0
    private var timerSec = 0
    private var videoMode = false
    private var ratio169 = false
    private var filterIdx = 0
    private var extIdx = 0
    private var stabil = true
    private var busy = false

    private val filterNames = listOf("Normal", "Hitam Putih", "Sepia", "Hangat", "Dingin", "Vivid", "Retro", "Kontras", "iPhone", "Canon")
    private val extNames = listOf("Biasa", "Auto", "HDR", "Malam", "Bokeh", "Wajah")
    private val extModes = listOf(
        ExtensionMode.NONE, ExtensionMode.AUTO, ExtensionMode.HDR,
        ExtensionMode.NIGHT, ExtensionMode.BOKEH, ExtensionMode.FACE_RETOUCH
    )

    private fun filterMatrix(i: Int): ColorMatrix? = when (i) {
        1 -> ColorMatrix().apply { setSaturation(0f) }
        2 -> ColorMatrix(floatArrayOf(.393f, .769f, .189f, 0f, 0f, .349f, .686f, .168f, 0f, 0f, .272f, .534f, .131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        3 -> ColorMatrix(floatArrayOf(1.1f, 0f, 0f, 0f, 8f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, .88f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        4 -> ColorMatrix(floatArrayOf(.9f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1.12f, 0f, 8f, 0f, 0f, 0f, 1f, 0f))
        5 -> ColorMatrix().apply { setSaturation(1.6f) }
        6 -> ColorMatrix().apply {
            setSaturation(.6f)
            postConcat(ColorMatrix(floatArrayOf(1.1f, 0f, 0f, 0f, 10f, 0f, 1f, 0f, 0f, 5f, 0f, 0f, .85f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
        }
        7 -> ColorMatrix(floatArrayOf(1.3f, 0f, 0f, 0f, -38f, 0f, 1.3f, 0f, 0f, -38f, 0f, 0f, 1.3f, 0f, -38f, 0f, 0f, 0f, 1f, 0f))
        8 -> ColorMatrix().apply {
            setSaturation(1.12f)
            postConcat(ColorMatrix(floatArrayOf(1.10f, 0f, 0f, 0f, -4f, 0f, 1.08f, 0f, 0f, -4f, 0f, 0f, 1.04f, 0f, -4f, 0f, 0f, 0f, 1f, 0f)))
        }
        9 -> ColorMatrix().apply {
            setSaturation(1.18f)
            postConcat(ColorMatrix(floatArrayOf(1.12f, 0f, 0f, 0f, -12f, 0f, 1.06f, 0f, 0f, -12f, 0f, 0f, 1.0f, 0f, -12f, 0f, 0f, 0f, 1f, 0f)))
        }
        else -> null
    }

    private val askPerm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else toast("Izin kamera dibutuhkan")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        val need = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT <= 28) need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        val miss = need.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (miss.isEmpty()) startCamera() else askPerm.launch(miss.toTypedArray())
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun pill(color: Int) = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(color) }

    private fun chip(t: String, click: (TextView) -> Unit): TextView = TextView(this).apply {
        text = t; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
        setPadding(dp(12), dp(7), dp(12), dp(7))
        background = pill(0x66000000)
        setOnClickListener { click(this) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        grid = GarisGrid(this).apply { visibility = View.GONE }
        root.addView(previewView)
        root.addView(grid)
        applyRatio()

        val scale = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val cam = camera ?: return true
                val z = cam.cameraInfo.zoomState.value ?: return true
                cam.cameraControl.setZoomRatio((z.zoomRatio * d.scaleFactor).coerceIn(z.minZoomRatio, z.maxZoomRatio))
                return true
            }
        })
        val tap = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean { focusAt(e.x, e.y); return true }
        })
        previewView.setOnTouchListener { _, e -> scale.onTouchEvent(e); tap.onTouchEvent(e); true }

        // bar atas
        flashBtn = chip("⚡ OFF") { flash = (flash + 1) % 3; updateFlash() }
        timerBtn = chip("⏱ OFF") { timerSec = when (timerSec) { 0 -> 3; 3 -> 10; else -> 0 }; it.text = "⏱ " + (if (timerSec == 0) "OFF" else "${timerSec}s") }
        val gridBtn = chip("▦ Grid") { grid.visibility = if (grid.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        val ratioBtn = chip("4:3") { if (!videoMode && recording == null) { ratio169 = !ratio169; it.text = if (ratio169) "16:9" else "4:3"; applyRatio(); bind() } }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(8), dp(36), dp(8), dp(8))
            for (b in listOf(flashBtn, timerBtn, gridBtn, ratioBtn)) {
                addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
            }
        }
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        recText = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; visibility = View.GONE
            setPadding(dp(12), dp(5), dp(12), dp(5)); background = pill(0xCCE53935.toInt())
        }
        root.addView(recText, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(92) })

        countText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 96f; visibility = View.GONE }
        root.addView(countText, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        focusRing = View(this).apply {
            alpha = 0f
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(2), 0xFFFFC107.toInt()); setColor(Color.TRANSPARENT) }
        }
        root.addView(focusRing, FrameLayout.LayoutParams(dp(64), dp(64)))

        // bagian bawah
        zoomText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f; text = "1.0x"; gravity = Gravity.CENTER }

        expoBar = SeekBar(this).apply { visibility = View.GONE; setPadding(dp(24), dp(4), dp(24), dp(4)) }
        val expoLabel = TextView(this).apply { text = "☀ Kecerahan"; setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER }

        val extRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), 0, dp(8), dp(6)) }
        extNames.forEachIndexed { i, n ->
            val c = chip(n) { extIdx = i; refreshExtChips(); if (!videoMode) bind() }
            extChips.add(c)
            extRow.addView(c, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        refreshExtChips()
        extScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(extRow) }

        stabilBtn = chip("🎥 Stabil ON") {
            if (recording == null) {
                stabil = !stabil
                it.text = if (stabil) "🎥 Stabil ON" else "🎥 Stabil OFF"
                bind()
            }
        }
        stabilBtn.visibility = View.GONE

        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), 0, dp(8), 0) }
        filterNames.forEachIndexed { i, n ->
            val c = chip(n) { filterIdx = i; refreshFilterChips(); applyPreviewFilter() }
            filterChips.add(c)
            filterRow.addView(c, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        refreshFilterChips()
        val filterScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(filterRow) }

        modePhoto = TextView(this).apply { text = "FOTO"; textSize = 14f; setPadding(dp(18), dp(8), dp(18), dp(8)); setOnClickListener { setMode(false) } }
        modeVideo = TextView(this).apply { text = "VIDEO"; textSize = 14f; setPadding(dp(18), dp(8), dp(18), dp(8)); setOnClickListener { setMode(true) } }
        val modeRow = LinearLayout(this).apply { gravity = Gravity.CENTER; addView(modePhoto); addView(modeVideo) }
        refreshModeLabels()

        val gallery = TextView(this).apply { text = "🖼"; textSize = 28f; gravity = Gravity.CENTER; setOnClickListener { openGallery() } }
        val flip = TextView(this).apply { text = "🔄"; textSize = 28f; gravity = Gravity.CENTER; setOnClickListener { flipCamera() } }
        shutter = View(this).apply { setOnClickListener { shoot() } }
        updateShutter()
        val shutterRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(gallery, LinearLayout.LayoutParams(0, dp(72), 1f))
            addView(shutter, LinearLayout.LayoutParams(dp(72), dp(72)))
            addView(flip, LinearLayout.LayoutParams(0, dp(72), 1f))
        }
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(24))
            setBackgroundColor(0x66000000)
            addView(zoomText); addView(expoLabel); addView(expoBar)
            addView(extScroll)
            addView(stabilBtn, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(6) })
            addView(filterScroll); addView(modeRow); addView(shutterRow)
        }
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
    }

    private fun applyRatio() {
        val w = resources.displayMetrics.widthPixels
        val h = if (ratio169 || videoMode) w * 16 / 9 else w * 4 / 3
        for (v in listOf<View>(previewView, grid)) v.layoutParams = FrameLayout.LayoutParams(w, h, Gravity.CENTER)
    }

    private fun refreshFilterChips() {
        filterChips.forEachIndexed { i, c ->
            val on = i == filterIdx
            c.setTextColor(if (on) Color.BLACK else Color.WHITE)
            c.background = pill(if (on) 0xFFFFC107.toInt() else 0x66000000)
        }
    }

    private fun refreshExtChips() {
        extChips.forEachIndexed { i, c ->
            val on = i == extIdx
            c.setTextColor(if (on) Color.BLACK else Color.WHITE)
            c.background = pill(if (on) 0xFF4CAF50.toInt() else 0x66000000)
        }
    }

    private fun refreshModeLabels() {
        modePhoto.setTextColor(if (!videoMode) 0xFFFFC107.toInt() else Color.WHITE)
        modeVideo.setTextColor(if (videoMode) 0xFFFFC107.toInt() else Color.WHITE)
    }

    private fun updateShutter() {
        val g = GradientDrawable()
        if (recording != null) {
            g.shape = GradientDrawable.RECTANGLE; g.cornerRadius = dp(8).toFloat(); g.setColor(Color.RED)
            shutter.background = InsetDrawable(g, dp(20))
        } else {
            g.shape = GradientDrawable.OVAL; g.setColor(if (videoMode) Color.RED else Color.WHITE)
            g.setStroke(dp(5), 0xFFCCCCCC.toInt())
            shutter.background = g
        }
    }

    private fun setMode(v: Boolean) {
        if (recording != null || busy || v == videoMode) return
        videoMode = v
        extScroll.visibility = if (v) View.GONE else View.VISIBLE
        stabilBtn.visibility = if (v) View.VISIBLE else View.GONE
        refreshModeLabels(); applyRatio(); updateShutter(); bind()
    }

    private fun flashMode() = when (flash) { 1 -> ImageCapture.FLASH_MODE_ON; 2 -> ImageCapture.FLASH_MODE_AUTO; else -> ImageCapture.FLASH_MODE_OFF }

    private fun updateFlash() {
        flashBtn.text = "⚡ " + listOf("OFF", "ON", "AUTO")[flash]
        imageCapture?.flashMode = flashMode()
        camera?.cameraControl?.enableTorch(videoMode && flash == 1)
    }

    private fun flipCamera() {
        if (recording != null || busy) return
        lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        bind()
    }

    private fun startCamera() {
        val f = ProcessCameraProvider.getInstance(this)
        val ex = ContextCompat.getMainExecutor(this)
        f.addListener({
            val p = f.get()
            provider = p
            val ef = ExtensionsManager.getInstanceAsync(this, p)
            ef.addListener({
                try { extMgr = ef.get() } catch (e: Exception) { extMgr = null }
                bind()
            }, ex)
        }, ex)
    }

    private fun setupExposure() {
        val cam = camera ?: return
        val st = cam.cameraInfo.exposureState
        if (!st.isExposureCompensationSupported) { expoBar.visibility = View.GONE; return }
        expoBar.visibility = View.VISIBLE
        val r = st.exposureCompensationRange
        expoBar.setOnSeekBarChangeListener(null)
        expoBar.max = r.upper - r.lower
        expoBar.progress = st.exposureCompensationIndex - r.lower
        expoBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                if (u) cam.cameraControl.setExposureCompensationIndex(p + r.lower)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

    private fun newRecorder(): Recorder = Recorder.Builder()
        .setQualitySelector(QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
        .build()

    @SuppressLint("UnsafeOptInUsageError")
    private fun newVideoCapture(stab: Boolean): VideoCapture<Recorder> {
        val b = VideoCapture.Builder(newRecorder())
        if (stab) {
            Camera2Interop.Extender(b).setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
            )
        }
        return b.build()
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun cekStabilizer() {
        if (!stabil) return
        try {
            val cam = camera ?: return
            val modes = Camera2CameraInfo.from(cam.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            if (modes == null || !modes.contains(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)) {
                toast("Stabilizer tidak didukung HP ini")
            }
        } catch (e: Exception) {
        }
    }

    private fun bind() {
        val p = provider ?: return
        p.unbindAll()
        val ar = if (ratio169 || videoMode) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3
        val preview = Preview.Builder().setTargetAspectRatio(ar).build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val base = CameraSelector.Builder().requireLensFacing(lens).build()
        var sel = base
        if (!videoMode && extIdx > 0) {
            val em = extMgr
            if (em != null && em.isExtensionAvailable(base, extModes[extIdx])) {
                sel = em.getExtensionEnabledCameraSelector(base, extModes[extIdx])
            } else {
                toast(extNames[extIdx] + " tidak didukung HP ini")
                extIdx = 0; refreshExtChips()
            }
        }
        try {
            if (videoMode) {
                val vc = newVideoCapture(stabil)
                camera = p.bindToLifecycle(this, sel, preview, vc)
                videoCapture = vc; imageCapture = null
                cekStabilizer()
            } else {
                val ic = ImageCapture.Builder().setTargetAspectRatio(ar)
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setFlashMode(flashMode()).build()
                imageCapture = ic; videoCapture = null
                camera = p.bindToLifecycle(this, sel, preview, ic)
            }
            camera?.cameraInfo?.zoomState?.observe(this) { zoomText.text = String.format(Locale.US, "%.1fx", it.zoomRatio) }
            camera?.cameraControl?.enableTorch(videoMode && flash == 1)
            setupExposure()
            applyPreviewFilter()
        } catch (e: Exception) {
            toast("Gagal membuka kamera: " + e.message)
        }
    }

    private fun applyPreviewFilter() {
        previewView.postDelayed({
            val tv = previewView.getChildAt(0) as? TextureView ?: return@postDelayed
            val paint = Paint()
            filterMatrix(filterIdx)?.let { paint.colorFilter = ColorMatrixColorFilter(it) }
            tv.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        }, 400)
    }

    private fun focusAt(x: Float, y: Float) {
        val cam = camera ?: return
        val pt = previewView.meteringPointFactory.createPoint(x, y)
        cam.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(pt).build())
        focusRing.x = previewView.left + x - dp(32)
        focusRing.y = previewView.top + y - dp(32)
        focusRing.alpha = 1f
        focusRing.animate().alpha(0f).setStartDelay(700).setDuration(300).start()
    }

    private fun shoot() {
        if (busy) return
        if (videoMode) { toggleRecord(); return }
        if (timerSec == 0) { capture(); return }
        busy = true
        object : CountDownTimer(timerSec * 1000L, 1000) {
            override fun onTick(ms: Long) { countText.visibility = View.VISIBLE; countText.text = ((ms + 999) / 1000).toString() }
            override fun onFinish() { countText.visibility = View.GONE; busy = false; capture() }
        }.start()
    }

    private fun capture() {
        val ic = imageCapture ?: return
        val tmp = File(cacheDir, "tmp_${System.currentTimeMillis()}.jpg")
        val meta = ImageCapture.Metadata().apply { isReversedHorizontal = lens == CameraSelector.LENS_FACING_FRONT }
        val opts = ImageCapture.OutputFileOptions.Builder(tmp).setMetadata(meta).build()
        previewView.alpha = 0.3f; previewView.animate().alpha(1f).setDuration(150).start()
        ic.takePicture(opts, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) { val fi = filterIdx; Thread { saveToGallery(tmp, fi) }.start() }
            override fun onError(e: ImageCaptureException) { toast("Gagal: " + e.message) }
        })
    }

    private fun saveToGallery(tmp: File, fi: Int) {
        try {
            val cv = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "KAMERA_" + stamp() + ".jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/KameraFullMod")
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: throw Exception("gagal menyimpan")
            contentResolver.openOutputStream(uri)!!.use { out ->
                if (fi == 0) tmp.inputStream().use { it.copyTo(out) }
                else {
                    val bmp = filtered(tmp, fi)
                    bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    bmp.recycle()
                }
            }
            tmp.delete()
            lastUri = uri
            runOnUiThread { toast("Foto tersimpan") }
        } catch (e: Exception) {
            runOnUiThread { toast("Gagal simpan: " + e.message) }
        }
    }

    private fun filtered(tmp: File, fi: Int): Bitmap {
        val src = BitmapFactory.decodeFile(tmp.path)
        val m = Matrix()
        when (ExifInterface(tmp.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        }
        val rot = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (rot !== src) src.recycle()
        val out = Bitmap.createBitmap(rot.width, rot.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { filterMatrix(fi)?.let { colorFilter = ColorMatrixColorFilter(it) } }
        Canvas(out).drawBitmap(rot, 0f, 0f, paint)
        rot.recycle()
        return out
    }

    @SuppressLint("MissingPermission")
    private fun toggleRecord() {
        val vc = videoCapture ?: return
        if (recording != null) { recording?.stop(); return }
        val cv = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "VID_" + stamp())
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/KameraFullMod")
        }
        val opts = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(cv).build()
        var pr = vc.output.prepareRecording(this, opts)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) pr = pr.withAudioEnabled()
        recording = pr.start(ContextCompat.getMainExecutor(this)) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> { recText.visibility = View.VISIBLE; recText.text = "● 00:00"; updateShutter() }
                is VideoRecordEvent.Status -> {
                    val s = ev.recordingStats.recordedDurationNanos / 1_000_000_000
                    recText.text = String.format(Locale.US, "● %02d:%02d", s / 60, s % 60)
                }
                is VideoRecordEvent.Finalize -> {
                    recording = null; recText.visibility = View.GONE; updateShutter()
                    if (!ev.hasError()) { lastUri = ev.outputResults.outputUri; toast("Video tersimpan") } else toast("Rekaman gagal")
                }
                else -> {}
            }
        }
        updateShutter()
    }

    private fun openGallery() {
        val u = lastUri
        if (u == null) { toast("Belum ada hasil"); return }
        val type = if (u.toString().contains("video")) "video/*" else "image/*"
        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
