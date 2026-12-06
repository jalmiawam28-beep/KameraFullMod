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

    private fun
