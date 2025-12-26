package dev.stiel.privatellm.model

import kotlinx.serialization.Serializable

@Serializable
data class InferenceResponse(val processedHiddenStates: Array<Array<FloatArray>>) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as InferenceResponse

        if (!processedHiddenStates.contentDeepEquals(other.processedHiddenStates)) return false

        return true
    }

    override fun hashCode(): Int {
        return processedHiddenStates.contentDeepHashCode()
    }
}