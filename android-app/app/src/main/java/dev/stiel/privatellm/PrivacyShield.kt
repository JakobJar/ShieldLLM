package dev.stiel.privatellm

import kotlin.math.ln
import java.util.Random

class PrivacyShield(val epsilon: Float = 1.0f, val sensitivity: Float = 1.0f) {
    private val random = Random()
    private val b = sensitivity / epsilon

    /**
     * Generates a single sample from the Laplace distribution
     */
    private fun nextLaplace(): Float {
        // We use 1.0 - nextFloat to avoid ln(0)
        val u1 = 1.0f - random.nextFloat()
        val u2 = 1.0f - random.nextFloat()

        // Difference of two independent exponential distributions
        val e1 = -b * ln(u1)
        val e2 = -b * ln(u2)
        return e1 - e2
    }

    /**
     * Applies noise to a 3D tensor (Batch x Sequence x HiddenDim)
     */
    fun applyNoise(hiddenStates: Array<Array<FloatArray>>) {
        for (i in hiddenStates.indices) { // Batch
            for (j in hiddenStates[i].indices) { // Sequence
                for (k in hiddenStates[i][j].indices) { // Hidden dimension
                    hiddenStates[i][j][k] += nextLaplace()
                }
            }
        }
    }
}