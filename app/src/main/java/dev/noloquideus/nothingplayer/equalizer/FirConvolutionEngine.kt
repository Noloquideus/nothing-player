package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.audio.AudioProcessor

/** Integration boundary for selecting the FIR / Convolution backend. */
object FirConvolutionEngine {
    fun create(
        impulseResponse: ConvolutionImpulseResponse = ConvolutionImpulseResponse.identity(),
    ): FirConvolutionAudioProcessor = FirConvolutionAudioProcessor(impulseResponse)

    /** Allows the engine to be passed to an existing Media3 renderer factory. */
    fun asAudioProcessor(
        impulseResponse: ConvolutionImpulseResponse = ConvolutionImpulseResponse.identity(),
    ): AudioProcessor = create(impulseResponse)
}
