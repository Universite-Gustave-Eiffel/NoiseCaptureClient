package org.noiseplanet.noisecapture.mock

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.noiseplanet.noisecapture.services.audio.AudioRecordingService
import org.noiseplanet.noisecapture.services.storage.FileSystemService
import kotlin.random.Random

class MockAudioRecordingService(
    private val fileSystemService: FileSystemService,
    private val scope: CoroutineScope,
) : AudioRecordingService {

    // - Properties

    override var recordingStartListener: AudioRecordingService.RecordingStartListener? = null
    override var recordingStopListener: AudioRecordingService.RecordingStopListener? = null

    private var ongoingRecordingFileName: String? = null


    // - Public functions

    override fun startRecordingToFile(outputFileName: String) {
        ongoingRecordingFileName = outputFileName
        recordingStartListener?.onRecordingStart()
    }

    override fun stopRecordingToFile() {
        ongoingRecordingFileName?.let { filename ->
            val url = "audio/$filename.mp3"
            scope.launch {
                fileSystemService.write(url, Random.nextBytes(1024))
                recordingStopListener?.onRecordingStop(url)
            }
        }
    }
}
