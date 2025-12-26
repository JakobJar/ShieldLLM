package dev.stiel.privatellm.model

import kotlinx.serialization.Serializable

@Serializable
data class InferenceRequest(val hiddenStates: Array<Array<FloatArray>>) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as InferenceRequest

        if (!hiddenStates.contentDeepEquals(other.hiddenStates)) return false

        return true
    }

    override fun hashCode(): Int {
        return hiddenStates.contentDeepHashCode()
    }
}