package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.Landmark
import kotlin.math.hypot

/** Distance in pixels between two normalised landmarks, so non-square frames do not distort ratios. */
internal fun pixelDistance(a: Landmark, b: Landmark, width: Int, height: Int): Float =
    hypot((a.x - b.x) * width, (a.y - b.y) * height)
