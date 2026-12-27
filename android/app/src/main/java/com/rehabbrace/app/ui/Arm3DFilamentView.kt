package com.rehabbrace.app.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.Matrix
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.android.TextureHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import com.rehabbrace.app.exercise.ElbowKinematicsFilter
import com.rehabbrace.app.model.ArmSide
import com.rehabbrace.app.model.BraceTelemetry
import com.rehabbrace.app.model.MuscleAtlas
import com.rehabbrace.app.model.PainMarker
import java.nio.ByteBuffer
import kotlin.math.abs

private const val TAG = "E-RahabFilament"

/**
 * Full-HD Native Google Filament 3D Engine with REAL PIXEL-LEVEL MUSCLE HIGHLIGHTING.
 * - ZERO floating dots/spheres!
 * - Reads the exact painted RGB cluster of each muscle (ECRL, ECRB, BB, B, BR, ED, PT, FCR, FCU, TB, D...)
 *   from anatomy_base.jpg and tints that exact muscle patch directly on the 3D arm surface
 *   while preserving fiber shading and white painted muscle labels!
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun Arm3DFilamentView(
    telemetry: BraceTelemetry,
    armSide: ArmSide,
    painMarkers: List<PainMarker>,
    isFrozen: Boolean,
    painModeEnabled: Boolean,
    onPainSpotPicked: (region: String, x: Float, y: Float, z: Float, elbowDeg: Float, twistDeg: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentCallback by rememberUpdatedState(onPainSpotPicked)
    val currentTelemetry by rememberUpdatedState(telemetry)
    val currentFrozen by rememberUpdatedState(isFrozen)
    val currentPainMode by rememberUpdatedState(painModeEnabled)
    val kinematics = remember { ElbowKinematicsFilter(alpha = 0.25f) }

    var activeSide by remember { mutableStateOf<ArmSide?>(null) }
    var holder by remember { mutableStateOf<FilamentArmHolder?>(null) }
    var renderError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        try { Utils.init() } catch (t: Throwable) {
            Log.e(TAG, "Utils.init failed", t)
            renderError = "3D engine unavailable on this device"
        }
        onDispose {
            try { holder?.destroy() } catch (_: Throwable) {}
            holder = null
        }
    }

    if (renderError != null) {
        Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(renderError ?: "3D error", color = Color.White, fontWeight = FontWeight.W700)
                Text("Live sensor angle tracking still works below.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
        return
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val sv = SurfaceView(ctx).apply {
                isClickable = true
                isFocusable = true
            }
            try {
                Utils.init()
                val h = FilamentArmHolder(sv) { region ->
                    if (currentPainMode) {
                        val pose = kinematics.applyRules(currentTelemetry)
                        currentCallback(region, 0f, 0f, 0f, pose.elbowFlexDeg, pose.forearmTwistDeg)
                    }
                }
                h.loadArm(armSide)
                h.syncHighlightedMuscles(painMarkers.filter { it.side == armSide })
                activeSide = armSide
                holder = h
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to init Filament arm viewer", t)
                renderError = "Could not start 3D renderer: ${t.javaClass.simpleName}"
            }
            sv
        },
        update = {
            val h = holder ?: return@AndroidView
            try {
                if (activeSide != armSide) {
                    h.loadArm(armSide)
                    activeSide = armSide
                }
                h.syncHighlightedMuscles(painMarkers.filter { it.side == armSide })
                if (!currentFrozen) {
                    val pose = kinematics.applyRules(currentTelemetry)
                    h.setTargetJointPose(
                        upperPitchDeg = pose.upperPitchDeg,
                        elbowFlexDeg = pose.elbowFlexDeg,
                        forearmTwistDeg = pose.forearmTwistDeg,
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Filament update error", t)
            }
        },
    )
}

private class FilamentArmHolder(
    private val surfaceView: SurfaceView,
    private val onTapMuscle: (region: String) -> Unit,
) : Choreographer.FrameCallback {

    private val viewer = ModelViewer(surfaceView)
    private val engine = viewer.engine
    private val scene = viewer.scene
    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private val tm = engine.transformManager
    private val choreographer = Choreographer.getInstance()

    private var upperAsset: FilamentAsset? = null
    private var forearmAsset: FilamentAsset? = null
    private var elbowCapAsset: FilamentAsset? = null
    private var currentSide: ArmSide = ArmSide.RIGHT
    private var liveTexture: Texture? = null
    private val texSampler = TextureSampler(
        TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
        TextureSampler.MagFilter.LINEAR,
        TextureSampler.WrapMode.REPEAT,
    )

    private var baseWidth = 0
    private var baseHeight = 0
    private var basePixels: IntArray? = null
    private var workPixels: IntArray? = null
    private var workBitmap: Bitmap? = null
    private var lastHighlightKey = ""
    private var destroyed = false

    private var orbitYawDeg = 16f
    private var orbitPitchDeg = 6f
    private var userScale = 1.0f

    private var targetUpper = 4f
    private var targetElbow = 26f
    private var targetTwist = 0f
    private var curUpper = 4f
    private var curElbow = 26f
    private var curTwist = 0f

    private val viewMat = FloatArray(16)
    private val upperLocalMat = FloatArray(16)
    private val upperMat = FloatArray(16)
    private val jointLocalMat = FloatArray(16)
    private val forearmWorldMat = FloatArray(16)

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var movedDist = 0f
    private var lastTapMs = 0L

    init {
        scene.skybox = Skybox.Builder().color(0.025f, 0.03f, 0.045f, 1.0f).build(engine)
        setupStudioLights()
        loadBaseTexture()
        setupDirectTouchControls()
        loadElbowCap()
        choreographer.postFrameCallback(this)
    }

    private fun loadBaseTexture() {
        try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val bmp = surfaceView.context.assets.open("models/anatomy_base.jpg").use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return
            baseWidth = bmp.width
            baseHeight = bmp.height
            val base = IntArray(baseWidth * baseHeight)
            bmp.getPixels(base, 0, baseWidth, 0, 0, baseWidth, baseHeight)
            bmp.recycle()
            basePixels = base
            workPixels = IntArray(base.size)
            workBitmap = Bitmap.createBitmap(baseWidth, baseHeight, Bitmap.Config.ARGB_8888)

            liveTexture = Texture.Builder()
                .width(baseWidth)
                .height(baseHeight)
                .levels(1)
                .sampler(Texture.Sampler.SAMPLER_2D)
                .format(Texture.InternalFormat.SRGB8_A8)
                .build(engine)
            uploadWorkPixels(base)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load base anatomy texture", t)
        }
    }

    private fun uploadWorkPixels(pixels: IntArray) {
        val bmp = workBitmap ?: return
        val tex = liveTexture ?: return
        bmp.setPixels(pixels, 0, baseWidth, 0, 0, baseWidth, baseHeight)
        TextureHelper.setBitmap(engine, tex, 0, bmp)
    }

    private fun bindLiveTextureToAssets() {
        val tex = liveTexture ?: return
        val rm = engine.renderableManager
        listOfNotNull(upperAsset, forearmAsset).forEach { asset ->
            for (entity in asset.entities) {
                val ri = rm.getInstance(entity)
                if (ri == 0) continue
                val primCount = rm.getPrimitiveCount(ri)
                for (p in 0 until primCount) {
                    try {
                        val mi = rm.getMaterialInstanceAt(ri, p)
                        mi.setParameter("baseColorMap", tex, texSampler)
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    /**
     * Highlights exact painted muscle patches directly on the 3D texture itself.
     * White painted text labels (ECRL, ECRB, BB...) stay sharp and un-tinted!
     */
    fun syncHighlightedMuscles(markers: List<PainMarker>) {
        if (destroyed) return
        val base = basePixels ?: return
        val work = workPixels ?: return
        val key = markers.joinToString("|") { "${MuscleAtlas.codeFromRegion(it.region)}:${it.intensity}" }
        if (key == lastHighlightKey) return
        lastHighlightKey = key

        System.arraycopy(base, 0, work, 0, base.size)

        if (markers.isNotEmpty()) {
            // Precompute active muscle RGB targets & tint color
            val targets = markers.mapNotNull { m ->
                val code = MuscleAtlas.codeFromRegion(m.region)
                val info = MuscleAtlas.findByCode(code) ?: return@mapNotNull null
                val tint = when {
                    m.intensity >= 7 -> intArrayOf(250, 45, 72)   // Bright Red
                    m.intensity >= 4 -> intArrayOf(255, 159, 10)  // Amber
                    else -> intArrayOf(48, 209, 88)               // Green
                }
                Triple(info, tint, info.tolerance * info.tolerance)
            }

            if (targets.isNotEmpty()) {
                for (i in work.indices) {
                    val px = base[i]
                    val pr = (px shr 16) and 0xFF
                    val pg = (px shr 8) and 0xFF
                    val pb = px and 0xFF
                    // Preserve white painted muscle text labels (ECRL, ECRB, BB, ED...)
                    if (pr > 225 && pg > 225 && pb > 225) continue

                    for ((info, tint, tolSq) in targets) {
                        val dr = pr - info.r
                        val dg = pg - info.g
                        val db = pb - info.b
                        if (dr * dr + dg * dg + db * db <= tolSq) {
                            // Rich glowing blend preserving original muscle fiber shading
                            val nr = (pr * 0.25f + tint[0] * 0.75f).toInt().coerceIn(0, 255)
                            val ng = (pg * 0.25f + tint[1] * 0.75f).toInt().coerceIn(0, 255)
                            val nb = (pb * 0.25f + tint[2] * 0.75f).toInt().coerceIn(0, 255)
                            work[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                            break
                        }
                    }
                }
            }
        }

        uploadWorkPixels(work)
        bindLiveTextureToAssets()
    }

    private fun setupStudioLights() {
        val key = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.97f, 0.94f)
            .intensity(115_000f)
            .direction(-0.35f, -0.45f, -0.82f)
            .castShadows(false)
            .build(engine, key)
        scene.addEntity(key)

        val fill = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.82f, 0.90f, 1.0f)
            .intensity(65_000f)
            .direction(0.55f, 0.30f, 0.78f)
            .castShadows(false)
            .build(engine, fill)
        scene.addEntity(fill)
    }

    private fun readAssetBuffer(path: String): ByteBuffer? = try {
        val bytes = surfaceView.context.assets.open(path).use { it.readBytes() }
        ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); rewind() }
    } catch (t: Throwable) {
        Log.e(TAG, "Missing GLB asset: $path", t)
        null
    }

    private fun loadElbowCap() {
        try {
            val buf = readAssetBuffer("models/elbow_cap.glb") ?: return
            val asset = assetLoader.createAsset(buf) ?: return
            resourceLoader.loadResources(asset)
            scene.addEntities(asset.entities)
            elbowCapAsset = asset
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load elbow_cap.glb", t)
        }
    }

    fun loadArm(side: ArmSide) {
        if (destroyed) return
        try {
            currentSide = side
            upperAsset?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it); upperAsset = null }
            forearmAsset?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it); forearmAsset = null }
            val prefix = if (side == ArmSide.LEFT) "left" else "right"

            readAssetBuffer("models/${prefix}_upper.glb")?.let { buf ->
                assetLoader.createAsset(buf)?.also {
                    resourceLoader.loadResources(it)
                    scene.addEntities(it.entities)
                    upperAsset = it
                }
            }
            readAssetBuffer("models/${prefix}_forearm.glb")?.let { buf ->
                assetLoader.createAsset(buf)?.also {
                    resourceLoader.loadResources(it)
                    scene.addEntities(it.entities)
                    forearmAsset = it
                }
            }
            bindLiveTextureToAssets()
            lastHighlightKey = "__force__"
            applyWorldTransforms()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load arm $side", t)
        }
    }

    fun setTargetJointPose(upperPitchDeg: Float, elbowFlexDeg: Float, forearmTwistDeg: Float) {
        targetUpper = upperPitchDeg
        targetElbow = elbowFlexDeg
        targetTwist = forearmTwistDeg
    }

    private fun applyWorldTransforms() {
        if (destroyed) return
        Matrix.setIdentityM(viewMat, 0)
        Matrix.scaleM(viewMat, 0, userScale, userScale, userScale)
        Matrix.rotateM(viewMat, 0, orbitPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(viewMat, 0, orbitYawDeg, 0f, 1f, 0f)

        Matrix.setIdentityM(upperLocalMat, 0)
        Matrix.rotateM(upperLocalMat, 0, curUpper, 1f, 0f, 0f)
        Matrix.multiplyMM(upperMat, 0, viewMat, 0, upperLocalMat, 0)

        upperAsset?.let { asset ->
            val inst = tm.getInstance(asset.root)
            if (inst != 0) tm.setTransform(inst, upperMat)
        }
        elbowCapAsset?.let { asset ->
            val inst = tm.getInstance(asset.root)
            if (inst != 0) tm.setTransform(inst, upperMat)
        }

        // True anatomical hinge axis (coronal axis perpendicular to upper-arm bone & anterior +Z)
        // and longitudinal forearm twist axis measured directly from the GLB arm meshes.
        // Rotating around raw world X/Y caused the tilted forearm to swing sideways and wobble in a cone.
        val isLeft = currentSide == ArmSide.LEFT
        val hingeX = if (isLeft) -0.9214f else -0.9206f
        val hingeY = if (isLeft) -0.3887f else 0.3904f
        val twistX = if (isLeft) 0.4475f else -0.4501f
        val twistY = -0.8448f
        val twistZ = 0.2913f

        Matrix.setIdentityM(jointLocalMat, 0)
        Matrix.rotateM(jointLocalMat, 0, curElbow, hingeX, hingeY, 0f)
        Matrix.rotateM(jointLocalMat, 0, curTwist, twistX, twistY, twistZ)
        Matrix.multiplyMM(forearmWorldMat, 0, upperMat, 0, jointLocalMat, 0)

        forearmAsset?.let { asset ->
            val inst = tm.getInstance(asset.root)
            if (inst != 0) tm.setTransform(inst, forearmWorldMat)
        }
    }

    private fun setupDirectTouchControls() {
        val scaleDet = ScaleGestureDetector(
            surfaceView.context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: ScaleGestureDetector): Boolean {
                    userScale = (userScale * d.scaleFactor).coerceIn(0.55f, 3.2f)
                    return true
                }
            },
        )
        surfaceView.setOnTouchListener { v, ev ->
            v.parent?.requestDisallowInterceptTouchEvent(true)
            scaleDet.onTouchEvent(ev)
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = ev.x; lastTouchY = ev.y; movedDist = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    if (ev.pointerCount == 1 && !scaleDet.isInProgress) {
                        val dx = ev.x - lastTouchX; val dy = ev.y - lastTouchY
                        orbitYawDeg += dx * 0.55f
                        orbitPitchDeg = (orbitPitchDeg + dy * 0.45f).coerceIn(-80f, 80f)
                        movedDist += abs(dx) + abs(dy)
                    }
                    lastTouchX = ev.x; lastTouchY = ev.y
                }
                MotionEvent.ACTION_UP -> {
                    if (movedDist < 18f) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 280L) {
                            orbitYawDeg = 16f; orbitPitchDeg = 6f; userScale = 1.0f; lastTapMs = 0L
                        } else {
                            lastTapMs = now
                            val ny = (ev.y / surfaceView.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val nx = (ev.x / surfaceView.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val muscle = MuscleAtlas.closestForTap(ny, nx)
                            onTapMuscle("${muscle.code} · ${muscle.fullName}")
                        }
                    }
                }
            }
            true
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (destroyed) return
        choreographer.postFrameCallback(this)
        try {
            if (surfaceView.holder.surface.isValid) {
                curUpper += (targetUpper - curUpper) * 0.22f
                curElbow += (targetElbow - curElbow) * 0.22f
                curTwist += (targetTwist - curTwist) * 0.22f
                applyWorldTransforms()
                viewer.render(frameTimeNanos)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Frame render error", t)
        }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        choreographer.removeFrameCallback(this)
        try {
            liveTexture?.let { engine.destroyTexture(it) }
            workBitmap?.recycle()
            upperAsset?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
            forearmAsset?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
            elbowCapAsset?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
            resourceLoader.destroy()
            assetLoader.destroy()
            materialProvider.destroy()
        } catch (t: Throwable) {
            Log.e(TAG, "Destroy error", t)
        }
    }
}
