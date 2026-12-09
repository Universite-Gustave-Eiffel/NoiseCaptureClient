package org.noiseplanet.noisecapture.services.measurement

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.noiseplanet.noisecapture.model.dao.LAeqMetrics
import org.noiseplanet.noisecapture.model.dao.LeqRecord
import org.noiseplanet.noisecapture.model.dao.LeqSequenceFragment
import org.noiseplanet.noisecapture.model.dao.LocationRecord
import org.noiseplanet.noisecapture.model.dao.LocationSequenceFragment
import org.noiseplanet.noisecapture.model.dao.Measurement
import org.noiseplanet.noisecapture.model.dao.QuestionnaireAnswers
import org.noiseplanet.noisecapture.util.geo.FeatureCollection


/**
 * Interact with measurements using various storage services for the different files
 * that constitute a measurement (measurement object, leq sequence, location sequence, etc)
 */
@Suppress("TooManyFunctions")
interface MeasurementService {

    // - Properties

    /**
     * Unique identifier of the ongoing measurement, if any.
     */
    val ongoingMeasurementUuid: String?


    // - Public functions

    /**
     * Gets all stored measurements.
     *
     * > Note: This only returns the base measurement objects but not the underlying leq
     *         and location sequences.
     *
     * @return List of all stored measurements on this device
     */
    suspend fun getAllMeasurements(): List<Measurement>

    /**
     * Gets a flow of all measurements, emitting a new value everytime a measurement is
     * created or deleted.
     *
     * Note: A new value won't be emitted if an existing measurement is updated.
     *
     * @return A [Flow] of all measurements in storage.
     */
    fun getAllMeasurementsFlow(): Flow<List<Measurement>>

    /**
     * Gets all the ids of stored measurements, assumed to be in a chronological order from oldest
     * to newest. This is useful for lazy loading measurements.
     *
     * @return List of all ids of stored measurements on this device
     */
    suspend fun getAllMeasurementIds(): List<String>

    /**
     * Gets a flow of all the ids of stored measurements, assumed to be in a chronological order
     * from oldest to newest. Emits a new value everytime a measurement is created or deleted.
     *
     * @return A [Flow] of all stored measurement ids.
     */
    fun getAllMeasurementIdsFlow(): Flow<List<String>>

    /**
     * Get a single measurement from its unique identifier.
     *
     * > Note: This only returns the base measurement objects but not the underlying leq
     *         and location sequences.
     *
     * @param uuid Measurement unique identifier
     *
     * @return Measurement object if found in local storage, null otherwise
     */
    suspend fun getMeasurement(uuid: String): Measurement?

    /**
     * Gets the total size of the given measurement in bytes. This includes the measurement file,
     * all attached leq and location sequence fragment files, and the size of the the optional
     * recorded audio clip.
     *
     * @param uuid Measurement unique identifier
     *
     * @return Size of measurement on disk, in bytes.
     */
    suspend fun getMeasurementSize(uuid: String): Long?

    /**
     * Subscribe to every updates made a particular measurement.
     *
     * @param uuid Measurement unique identifier
     *
     * @return A [Flow] of measurement values, null if there is no measurement for the
     *         given identifier.
     */
    fun getMeasurementFlow(uuid: String): Flow<Measurement?>

    /**
     * Gets all Leq values for a measurement in the form of sequence fragments.
     *
     * @param uuid Measurement unique identifier
     *
     * @return List of [LeqSequenceFragment]
     */
    suspend fun getLeqSequenceForMeasurement(uuid: String): List<LeqSequenceFragment>

    /**
     * Gets all location values for a measurement in the form of sequence fragments.
     *
     * @param uuid Measurement unique identifier
     *
     * @return List of [LocationSequenceFragment]
     */
    suspend fun getLocationSequenceForMeasurement(uuid: String): List<LocationSequenceFragment>

    /**
     * Starts a new ongoing measurement.
     * This will create a new mutable measurement object internally, then
     * Leq and location values can be pushed to this measurement as the
     * recording session goes.
     *
     * @param uuid Optional custom UUID. If not provided, it will be randomly generated.
     */
    fun openOngoingMeasurement(uuid: String? = null)

    /**
     * Gets a flow of leq metrics (min/max/average) for the ongoing measurement, or
     * null if no measurement is currently running.
     *
     * @return Ongoing measurement leq metrics updated in real time.
     */
    fun getOngoingMeasurementLaeqMetricsFlow(): StateFlow<LAeqMetrics?>

    /**
     * Pushes a new [LeqRecord] to the current ongoing measurement.
     *
     * @param record Record to be pushed.
     */
    suspend fun pushToOngoingMeasurement(record: LeqRecord)

    /**
     * Pushes a new [LocationRecord] to the current ongoing measurement.
     *
     * @param record Record to be pushed.
     */
    suspend fun pushToOngoingMeasurement(record: LocationRecord)

    /**
     * Sets the name of recorded audio for the ongoing measurement.
     *
     * @param fileName Recorded audio file name.
     */
    fun setOngoingMeasurementRecordedAudioName(fileName: String)

    /**
     * Closes the ongoing measurement, saving every remaining data to local storage.
     */
    suspend fun closeOngoingMeasurement()

    /**
     * Calculates summary values for the given measurement and updates its locally
     * stored definition.
     * Since for long measurement this process can take a while,
     * it is not performed automatically and needs to be triggered at the desired time.
     *
     * @param measurement Incoming measurement.
     * @return Updated measurement with summary property.
     */
    suspend fun calculateSummary(measurement: Measurement): Measurement

    /**
     * Stores the given questionnaire answers into the given measurement.
     *
     * @param uuid Measurement unique identifier.
     * @param answers Questionnaire answers.
     */
    suspend fun saveQuestionnaireAnswersForMeasurement(uuid: String, answers: QuestionnaireAnswers)

    /**
     * Gets the GeoJson representation of this measurement.
     * See [org.noiseplanet.noisecapture.util.geo.GeoJsonBuilder] for implementation details.
     * The first time this method is called, calculates and stores the result, then for further
     * calls, just returns the precalculated representation.
     */
    suspend fun getMeasurementAsGeoJson(uuid: String): FeatureCollection

    /**
     * Offers to the end user to download the raw measurement data with the given ID as a zip archive.
     * Download flow might differ from platform to platform.
     *
     * @param uuid Measurement unique identifier.
     */
    suspend fun downloadRawMeasurement(uuid: String)

    /**
     * Deletes the measurement's associated audio record (if any).
     *
     * @param measurement Measurement.
     */
    suspend fun deleteMeasurementAssociatedAudio(measurement: Measurement)

    /**
     * Deletes the measurement with the given id.
     *
     * @param measurement Measurement.
     */
    suspend fun deleteMeasurement(measurement: Measurement)
}
