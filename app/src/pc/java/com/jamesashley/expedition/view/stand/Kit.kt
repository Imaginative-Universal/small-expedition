package com.jamesashley.expedition.kit
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.*
object Kit { var TAG = "x" }
class Ctx2(val assets: android.content.res.AssetManager)
class SceneContext(val context: android.content.Context, val root: Entity) { val poses = arrayOf(Pose(), Pose()); val pinches = arrayOfNulls<Closed>(2); lateinit var scope: kotlinx.coroutines.CoroutineScope; var eyeHeight = 1.6f; var eye = Vector3(0f, 1.6f, 0f); var look = Vector3(0f, 0f, -1f); var yaw = 0f; var autoplay = false; var faking = false; val fake: Array<Any?> = arrayOf(null, null); var jointPos: Array<Vector3?> = arrayOfNulls(52); fun flag(n: String) = false }

/** Of the kit's HandPose and pinch what view/ reads; a picture sets it to put a hand there. */
class Pose { var tracked = false; var indexTip: Vector3? = null; var thumbTip: Vector3? = null; var wrist = Vector3(0f, 0f, 0f); var forward = Vector3(0f, 0f, -1f) }
class Closed(val closed: Boolean)
