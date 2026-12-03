package com.drivesense.ai.ai

/** Indices into MediaPipe's 468-point face mesh. */
object LandmarkIndices {
    // Eye order for EAR: outer corner, upper 1, upper 2, inner corner, lower 2, lower 1.
    val RIGHT_EYE = intArrayOf(33, 160, 158, 133, 153, 144)
    val LEFT_EYE = intArrayOf(362, 385, 387, 263, 373, 380)

    // Inner lip vertical pairs (upper, lower) and mouth corners.
    val MOUTH_VERTICAL_PAIRS = arrayOf(intArrayOf(82, 87), intArrayOf(13, 14), intArrayOf(312, 317))
    const val MOUTH_LEFT_CORNER = 78
    const val MOUTH_RIGHT_CORNER = 308

    // Iris (needs the 478-point mesh). Each eye: outer corner, inner corner, iris centre.
    const val RIGHT_EYE_INNER = 133
    const val RIGHT_IRIS_CENTER = 468
    const val LEFT_EYE_INNER = 362
    const val LEFT_IRIS_CENTER = 473
    const val IRIS_LANDMARK_COUNT = 478
    val IRIS_POINTS = intArrayOf(468, 469, 470, 471, 472, 473, 474, 475, 476, 477)

    // Head pose reference points.
    const val NOSE_TIP = 1
    const val FACE_EDGE_A = 234 // image-left cheek edge
    const val FACE_EDGE_B = 454 // image-right cheek edge
    const val CHIN = 152
    const val RIGHT_EYE_OUTER = 33
    const val LEFT_EYE_OUTER = 263
}
