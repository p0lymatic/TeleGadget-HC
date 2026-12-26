package ru.plmtc.telegadget.hc

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CervicalMucusRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.IntermenstrualBleedingRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OvulationTestRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PlannedExerciseSessionRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SexualActivityRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.reflect.KClass

enum class HcGroup(val id: String, val label: String) {
    VITALS("vitals", "Vitals"),
    ACTIVITY("activity", "Activity"),
    SLEEP_MIND("sleep", "Sleep"),
    WORKOUTS("workouts", "Workouts"),
    BODY("body", "Body"),
    NUTRITION_CYCLE("nutrition", "Nutrition & Cycle"),
}

enum class HcCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val group: HcGroup,
    val protocolType: String,
    val permission: String,
    val requiredFeature: Int? = null,
) {
    // --- Vitals (10) ---
    HEART_RATE(
        "heart_rate", "Heart Rate", "Continuous & spot BPM samples",
        HcGroup.VITALS, "activity", HealthPermission.getReadPermission(HeartRateRecord::class),
    ),
    RESTING_HR(
        "resting_hr", "Resting Heart Rate", "Daily resting BPM baseline",
        HcGroup.VITALS, "heart_rate_resting", HealthPermission.getReadPermission(RestingHeartRateRecord::class),
    ),
    HRV(
        "hrv", "HRV (RMSSD)", "Heart rate variability in ms",
        HcGroup.VITALS, "hrv_values", HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
    ),
    SPO2(
        "spo2", "Blood Oxygen (SpO2)", "Overnight & spot saturation %",
        HcGroup.VITALS, "spo2", HealthPermission.getReadPermission(OxygenSaturationRecord::class),
    ),
    RESPIRATORY(
        "respiratory", "Respiratory Rate", "Breaths per minute during sleep",
        HcGroup.VITALS, "respiratory_rate", HealthPermission.getReadPermission(RespiratoryRateRecord::class),
    ),
    SKIN_TEMP(
        "skin_temp", "Skin Temperature", "Nightly wrist temperature & delta",
        HcGroup.VITALS, "temperature", HealthPermission.getReadPermission(SkinTemperatureRecord::class),
        HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE,
    ),
    BODY_TEMP(
        "body_temp", "Body Temperature", "Core body temperature °C",
        HcGroup.VITALS, "temperature", HealthPermission.getReadPermission(BodyTemperatureRecord::class),
    ),
    BASAL_BODY_TEMP(
        "basal_body_temp", "Basal Body Temperature", "Morning resting temperature °C",
        HcGroup.VITALS, "temperature", HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class),
    ),
    BLOOD_PRESSURE(
        "blood_pressure", "Blood Pressure", "Systolic & diastolic mmHg",
        HcGroup.VITALS, "blood_pressure", HealthPermission.getReadPermission(BloodPressureRecord::class),
    ),
    BLOOD_GLUCOSE(
        "blood_glucose", "Blood Glucose", "Glucose mmol/L & mg/dL",
        HcGroup.VITALS, "metrics", HealthPermission.getReadPermission(BloodGlucoseRecord::class),
    ),

    // --- Activity & Fitness (12) ---
    STEPS(
        "steps", "Steps", "Daily totals & interval counts",
        HcGroup.ACTIVITY, "activity", HealthPermission.getReadPermission(StepsRecord::class),
    ),
    STEPS_CADENCE(
        "steps_cadence", "Steps Cadence", "Steps per minute series",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(StepsCadenceRecord::class),
    ),
    ACTIVE_CALORIES(
        "active_calories", "Active Calories", "Active energy burned (kcal)",
        HcGroup.ACTIVITY, "activity", HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
    ),
    TOTAL_CALORIES(
        "total_calories", "Total Calories", "Total daily energy expenditure",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    ),
    DISTANCE(
        "distance", "Distance", "Walking & running distance",
        HcGroup.ACTIVITY, "activity", HealthPermission.getReadPermission(DistanceRecord::class),
    ),
    ELEVATION(
        "elevation", "Elevation Gained", "Vertical climb in meters",
        HcGroup.ACTIVITY, "altitude", HealthPermission.getReadPermission(ElevationGainedRecord::class),
    ),
    FLOORS(
        "floors", "Floors Climbed", "Stairs & floors ascended",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(FloorsClimbedRecord::class),
    ),
    SPEED(
        "speed", "Speed", "Movement velocity m/s & km/h",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(SpeedRecord::class),
    ),
    POWER(
        "power", "Power Output", "Cycling & workout watts",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(PowerRecord::class),
    ),
    CYCLING_CADENCE(
        "cycling_cadence", "Cycling Cadence", "Pedaling revolutions per min",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(CyclingPedalingCadenceRecord::class),
    ),
    VO2_MAX(
        "vo2_max", "VO2 Max", "Cardio fitness mL/kg/min",
        HcGroup.ACTIVITY, "vo2max", HealthPermission.getReadPermission(Vo2MaxRecord::class),
    ),
    WHEELCHAIR_PUSHES(
        "wheelchair_pushes", "Wheelchair Pushes", "Wheelchair propulsion counts",
        HcGroup.ACTIVITY, "metrics", HealthPermission.getReadPermission(WheelchairPushesRecord::class),
    ),

    // --- Sleep & Mindfulness (2) ---
    SLEEP(
        "sleep", "Sleep Stages", "Deep, light, REM & awake phases",
        HcGroup.SLEEP_MIND, "sleep_sessions", HealthPermission.getReadPermission(SleepSessionRecord::class),
    ),
    MINDFULNESS(
        "mindfulness", "Mindfulness", "Meditation & breathing sessions",
        HcGroup.SLEEP_MIND, "metrics", HealthPermission.getReadPermission(MindfulnessSessionRecord::class),
        HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION,
    ),

    // --- Workouts (2) ---
    WORKOUTS(
        "workouts", "Exercise Sessions", "Recorded workouts & GPS routes",
        HcGroup.WORKOUTS, "workouts", HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    ),
    PLANNED_WORKOUTS(
        "planned_workouts", "Planned Workouts", "Scheduled training plans",
        HcGroup.WORKOUTS, "metrics", HealthPermission.getReadPermission(PlannedExerciseSessionRecord::class),
        HealthConnectFeatures.FEATURE_PLANNED_EXERCISE,
    ),

    // --- Body Measurements (7) ---
    WEIGHT(
        "weight", "Weight", "Body mass in kg",
        HcGroup.BODY, "weight", HealthPermission.getReadPermission(WeightRecord::class),
    ),
    HEIGHT(
        "height", "Height", "Stature in cm",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(HeightRecord::class),
    ),
    BODY_FAT(
        "body_fat", "Body Fat", "Body fat percentage %",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(BodyFatRecord::class),
    ),
    LEAN_BODY_MASS(
        "lean_body_mass", "Lean Body Mass", "Fat-free mass in kg",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(LeanBodyMassRecord::class),
    ),
    BODY_WATER(
        "body_water", "Body Water Mass", "Total body water in kg",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(BodyWaterMassRecord::class),
    ),
    BONE_MASS(
        "bone_mass", "Bone Mass", "Skeletal bone mass in kg",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(BoneMassRecord::class),
    ),
    BMR(
        "bmr", "Basal Metabolic Rate", "Resting metabolism kcal/day",
        HcGroup.BODY, "metrics", HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
    ),

    // --- Nutrition & Cycle (8) ---
    HYDRATION(
        "hydration", "Hydration", "Water intake in mL",
        HcGroup.NUTRITION_CYCLE, "hydration", HealthPermission.getReadPermission(HydrationRecord::class),
    ),
    NUTRITION(
        "nutrition", "Nutrition", "Meals, macros, caffeine & vitamins",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(NutritionRecord::class),
    ),
    MENSTRUATION_FLOW(
        "menstruation_flow", "Menstruation Flow", "Daily flow intensity logs",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(MenstruationFlowRecord::class),
    ),
    MENSTRUATION_PERIOD(
        "menstruation_period", "Menstruation Period", "Menstrual cycle period spans",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(MenstruationPeriodRecord::class),
    ),
    OVULATION_TEST(
        "ovulation_test", "Ovulation Test", "Ovulation test outcomes",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(OvulationTestRecord::class),
    ),
    CERVICAL_MUCUS(
        "cervical_mucus", "Cervical Mucus", "Appearance & sensation logs",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(CervicalMucusRecord::class),
    ),
    INTERMENSTRUAL_BLEEDING(
        "intermenstrual_bleeding", "Intermenstrual Bleeding", "Spotting event timestamps",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(IntermenstrualBleedingRecord::class),
    ),
    SEXUAL_ACTIVITY(
        "sexual_activity", "Sexual Activity", "Logged events & protection",
        HcGroup.NUTRITION_CYCLE, "metrics", HealthPermission.getReadPermission(SexualActivityRecord::class),
    ),
}

enum class HcSdkAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class SleepSummary(
    val startTs: Long,
    val endTs: Long,
    val totalMs: Long,
    val deepMs: Long,
    val lightMs: Long,
    val remMs: Long,
    val awakeMs: Long,
)

data class HcLatestSummary(
    val stepsToday: Int = 0,
    val activeCaloriesToday: Int = 0,
    val totalCaloriesToday: Int = 0,
    val distanceMetersToday: Int = 0,
    val hydrationMlToday: Int = 0,
    val floorsToday: Double = 0.0,
    val elevationMetersToday: Double = 0.0,
    val heartRateBpm: Int? = null,
    val heartRateTs: Long = 0L,
    val restingHrBpm: Int? = null,
    val restingHrTs: Long = 0L,
    val spo2Percent: Int? = null,
    val spo2Ts: Long = 0L,
    val hrvRmssdMs: Double? = null,
    val hrvTs: Long = 0L,
    val respiratoryRate: Double? = null,
    val respiratoryTs: Long = 0L,
    val tempCelsius: Double? = null,
    val tempType: String = "skin",
    val tempTs: Long = 0L,
    val vo2Max: Double? = null,
    val vo2MaxTs: Long = 0L,
    val weightKg: Double? = null,
    val weightTs: Long = 0L,
    val bodyFatPercent: Double? = null,
    val bodyFatTs: Long = 0L,
    val bloodGlucoseMmol: Double? = null,
    val bloodGlucoseTs: Long = 0L,
    val bpSystolic: Int? = null,
    val bpDiastolic: Int? = null,
    val bpTs: Long = 0L,
    val lastSleep: SleepSummary? = null,
    val workoutsCount: Int = 0,
    val lastWorkoutTitle: String? = null,
    val lastWorkoutDurationMin: Int? = null,
    val categoryCounts: Map<String, Int> = emptyMap(),
    val categoryLatestText: Map<String, String> = emptyMap(),
    val readTs: Long = 0L,
) {
    fun toLatestJson(): JSONObject = JSONObject().apply {
        put("steps_today", stepsToday)
        if (activeCaloriesToday > 0) put("active_calories_today", activeCaloriesToday)
        if (totalCaloriesToday > 0) put("total_calories_today", totalCaloriesToday)
        if (distanceMetersToday > 0) put("distance_m_today", distanceMetersToday)
        if (hydrationMlToday > 0) put("hydration_ml_today", hydrationMlToday)
        if (floorsToday > 0.0) put("floors_today", round1(floorsToday))
        if (elevationMetersToday > 0.0) put("elevation_m_today", round1(elevationMetersToday))
        if (heartRateBpm != null) put("heart_rate", JSONObject().put("ts", heartRateTs).put("bpm", heartRateBpm))
        if (restingHrBpm != null) put("heart_rate_resting", JSONObject().put("ts", restingHrTs).put("bpm", restingHrBpm))
        if (spo2Percent != null) put("spo2", JSONObject().put("ts", spo2Ts).put("percent", spo2Percent))
        if (hrvRmssdMs != null) put("hrv", JSONObject().put("ts", hrvTs).put("rmssd_ms", round1(hrvRmssdMs)))
        if (respiratoryRate != null) put("respiratory_rate", JSONObject().put("ts", respiratoryTs).put("breaths_per_min", round1(respiratoryRate)))
        if (tempCelsius != null) put("temperature", JSONObject().put("ts", tempTs).put("celsius", round2(tempCelsius)).put("temp_type", tempType))
        if (vo2Max != null) put("vo2max", JSONObject().put("ts", vo2MaxTs).put("value", round1(vo2Max)))
        if (weightKg != null) put("weight", JSONObject().put("ts", weightTs).put("weight_kg", round1(weightKg)))
        if (bodyFatPercent != null) put("body_fat", JSONObject().put("ts", bodyFatTs).put("percent", round1(bodyFatPercent)))
        if (bloodGlucoseMmol != null) put("blood_glucose", JSONObject().put("ts", bloodGlucoseTs).put("mmol_l", round2(bloodGlucoseMmol)))
        if (bpSystolic != null && bpDiastolic != null) {
            put("blood_pressure", JSONObject().put("ts", bpTs).put("systolic", bpSystolic).put("diastolic", bpDiastolic))
        }
        if (lastSleep != null) {
            put(
                "sleep_last",
                JSONObject().apply {
                    put("start_ts", lastSleep.startTs)
                    put("end_ts", lastSleep.endTs)
                    put("total_ms", lastSleep.totalMs)
                    put("deep_ms", lastSleep.deepMs)
                    put("light_ms", lastSleep.lightMs)
                    put("rem_ms", lastSleep.remMs)
                    put("awake_ms", lastSleep.awakeMs)
                }
            )
        }
    }
}

data class HcCollectionResult(
    val summary: HcLatestSummary,
    val batches: Map<String, List<JSONObject>>,
    val maxTsByType: Map<String, Long>,
    val grantedPermissions: Set<String>,
    val unsupportedCategories: Set<String>,
    val backgroundSupported: Boolean,
    val backgroundGranted: Boolean,
    val historySupported: Boolean,
    val historyGranted: Boolean,
)

private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

object HealthConnectReader {
    private const val TAG = "TGHealthConnect"

    fun checkAvailability(ctx: Context): HcSdkAvailability =
        when (HealthConnectClient.getSdkStatus(ctx)) {
            HealthConnectClient.SDK_AVAILABLE -> HcSdkAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcSdkAvailability.UPDATE_REQUIRED
            else -> HcSdkAvailability.UNAVAILABLE
        }

    fun uniqueDataPermissions(): Set<String> = HcCategory.entries.map { it.permission }.toSet()

    fun getRequestablePermissions(ctx: Context): Set<String> {
        if (checkAvailability(ctx) != HcSdkAvailability.AVAILABLE) return emptySet()
        val client = HealthConnectClient.getOrCreate(ctx)
        fun featureOk(f: Int): Boolean = runCatching {
            client.features.getFeatureStatus(f) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)

        val perms = LinkedHashSet<String>()
        for (cat in HcCategory.entries) {
            if (cat.requiredFeature == null || featureOk(cat.requiredFeature)) {
                perms.add(cat.permission)
            }
        }
        if (featureOk(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)) {
            perms.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
        }
        if (featureOk(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)) {
            perms.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
        return perms
    }

    suspend fun collect(
        ctx: Context,
        lookbackHours: Int = HcPrefs.getLookbackHours(ctx),
        enabledCategories: Set<String> = HcPrefs.getEnabledCategoryIds(ctx),
        fromOverrideMs: Long? = null,
        toOverrideMs: Long? = null,
        respectCursors: Boolean = true,
    ): HcCollectionResult {
        if (checkAvailability(ctx) != HcSdkAvailability.AVAILABLE) {
            return HcCollectionResult(
                summary = HcLatestSummary(readTs = System.currentTimeMillis()),
                batches = emptyMap(),
                maxTsByType = emptyMap(),
                grantedPermissions = emptySet(),
                unsupportedCategories = emptySet(),
                backgroundSupported = false,
                backgroundGranted = false,
                historySupported = false,
                historyGranted = false,
            )
        }

        val client = HealthConnectClient.getOrCreate(ctx)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        fun featureOk(f: Int): Boolean = runCatching {
            client.features.getFeatureStatus(f) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)

        val bgSupported = featureOk(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)
        val bgGranted = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted
        val histSupported = featureOk(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY)
        val histGranted = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted
        val unsupported = HcCategory.entries
            .filter { it.requiredFeature != null && !featureOk(it.requiredFeature) }
            .map { it.id }
            .toSet()

        val nowMs = toOverrideMs ?: System.currentTimeMillis()
        val defaultFromMs = fromOverrideMs ?: (nowMs - lookbackHours * 3_600_000L)
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val todayStr = LocalDate.now().toString()
        val nowInstant = Instant.ofEpochMilli(nowMs)
        val fullWindow = TimeRangeFilter.between(Instant.ofEpochMilli(defaultFromMs), nowInstant)
        val extendedWindow = TimeRangeFilter.between(
            Instant.ofEpochMilli(minOf(defaultFromMs, nowMs - 30L * 24 * 3_600_000L)),
            nowInstant,
        )

        fun hasAccess(cat: HcCategory): Boolean =
            cat.id !in unsupported && cat.permission in granted && cat.id in enabledCategories

        fun cursorFor(dataType: String): Long =
            if (respectCursors && fromOverrideMs == null) HcPrefs.getCursor(ctx, dataType) else 0L

        val batches = LinkedHashMap<String, MutableList<JSONObject>>()
        val maxTsByType = LinkedHashMap<String, Long>()
        val categoryCounts = LinkedHashMap<String, Int>()
        val categoryLatest = LinkedHashMap<String, String>()

        fun addSample(dataType: String, ts: Long, sample: JSONObject) {
            batches.getOrPut(dataType) { mutableListOf() }.add(sample)
            val prev = maxTsByType[dataType] ?: 0L
            if (ts > prev) maxTsByType[dataType] = ts
        }

        fun addMetric(
            metricType: String,
            metricName: String,
            ts: Long,
            score: Double,
            uom: String,
            extra: (JSONObject.() -> Unit)? = null,
        ) {
            val obj = JSONObject().apply {
                put("ts", ts)
                put("metric_type", metricType)
                put("metric_name", metricName)
                put("score", score)
                put("uom", uom)
                extra?.invoke(this)
            }
            addSample("metrics", ts, obj)
        }

        var stepsToday = 0
        var activeCalToday = 0
        var totalCalToday = 0
        var distanceMetersToday = 0
        var hydrationMlToday = 0
        var floorsToday = 0.0
        var elevationMetersToday = 0.0
        var latestHr: Int? = null
        var latestHrTs = 0L
        var latestRestingHr: Int? = null
        var latestRestingHrTs = 0L
        var latestSpo2: Int? = null
        var latestSpo2Ts = 0L
        var latestHrv: Double? = null
        var latestHrvTs = 0L
        var latestResp: Double? = null
        var latestRespTs = 0L
        var latestTemp: Double? = null
        var latestTempType = "skin"
        var latestTempTs = 0L
        var latestVo2: Double? = null
        var latestVo2Ts = 0L
        var latestWeight: Double? = null
        var latestWeightTs = 0L
        var latestBodyFat: Double? = null
        var latestBodyFatTs = 0L
        var latestGlucose: Double? = null
        var latestGlucoseTs = 0L
        var latestBpSys: Int? = null
        var latestBpDia: Int? = null
        var latestBpTs = 0L
        var lastSleep: SleepSummary? = null
        var workoutsCount = 0
        var lastWorkoutTitle: String? = null
        var lastWorkoutDurationMin: Int? = null

        // --- Today Aggregates ---
        runCatching {
            val metrics = buildSet {
                if (hasAccess(HcCategory.STEPS)) add(StepsRecord.COUNT_TOTAL)
                if (hasAccess(HcCategory.ACTIVE_CALORIES)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                if (hasAccess(HcCategory.TOTAL_CALORIES)) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
                if (hasAccess(HcCategory.DISTANCE)) add(DistanceRecord.DISTANCE_TOTAL)
                if (hasAccess(HcCategory.HYDRATION)) add(HydrationRecord.VOLUME_TOTAL)
                if (hasAccess(HcCategory.FLOORS)) add(FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL)
                if (hasAccess(HcCategory.ELEVATION)) add(ElevationGainedRecord.ELEVATION_GAINED_TOTAL)
            }
            if (metrics.isNotEmpty() && nowInstant.isAfter(todayStart)) {
                val agg = client.aggregate(
                    AggregateRequest(metrics = metrics, timeRangeFilter = TimeRangeFilter.between(todayStart, nowInstant))
                )
                if (hasAccess(HcCategory.STEPS)) {
                    stepsToday = (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt().coerceAtLeast(0)
                    if (stepsToday > 0) categoryLatest[HcCategory.STEPS.id] = String.format(Locale.US, "%,d today", stepsToday)
                }
                if (hasAccess(HcCategory.ACTIVE_CALORIES)) {
                    activeCalToday = (agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0).roundToInt()
                    if (activeCalToday > 0) categoryLatest[HcCategory.ACTIVE_CALORIES.id] = "$activeCalToday kcal"
                }
                if (hasAccess(HcCategory.TOTAL_CALORIES)) {
                    totalCalToday = (agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0).roundToInt()
                    if (totalCalToday > 0) categoryLatest[HcCategory.TOTAL_CALORIES.id] = "$totalCalToday kcal"
                }
                if (hasAccess(HcCategory.DISTANCE)) {
                    distanceMetersToday = (agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0).roundToInt()
                    if (distanceMetersToday > 0) categoryLatest[HcCategory.DISTANCE.id] = String.format(Locale.US, "%.2f km", distanceMetersToday / 1000.0)
                }
                if (hasAccess(HcCategory.HYDRATION)) {
                    hydrationMlToday = (agg[HydrationRecord.VOLUME_TOTAL]?.inMilliliters ?: 0.0).roundToInt()
                    if (hydrationMlToday > 0) categoryLatest[HcCategory.HYDRATION.id] = "$hydrationMlToday mL"
                }
                if (hasAccess(HcCategory.FLOORS)) {
                    floorsToday = agg[FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL] ?: 0.0
                    if (floorsToday > 0.0) categoryLatest[HcCategory.FLOORS.id] = String.format(Locale.US, "%.1f fl", floorsToday)
                }
                if (hasAccess(HcCategory.ELEVATION)) {
                    elevationMetersToday = agg[ElevationGainedRecord.ELEVATION_GAINED_TOTAL]?.inMeters ?: 0.0
                    if (elevationMetersToday > 0.0) categoryLatest[HcCategory.ELEVATION.id] = String.format(Locale.US, "%.0f m", elevationMetersToday)
                }
            }
        }.onFailure { Log.w(TAG, "Aggregate error: ${it.message}") }

        // 1. Steps -> activity
        if (hasAccess(HcCategory.STEPS)) {
            safeRead("steps") {
                val cur = cursorFor("activity")
                val recs = readAll(client, StepsRecord::class, fullWindow)
                categoryCounts[HcCategory.STEPS.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val count = r.count.toInt()
                    if (count > 0 && (!respectCursors || ts > cur)) {
                        addSample(
                            "activity",
                            ts,
                            JSONObject().apply {
                                put("ts", ts)
                                put("steps", count)
                                put("heart_rate", JSONObject.NULL)
                                put("kind", "ACTIVITY")
                                put("raw_kind", 1)
                                put("raw_intensity", 0)
                                put("intensity", 0.0)
                            }
                        )
                    }
                }
            }
        }

        // 2. Heart Rate -> activity
        if (hasAccess(HcCategory.HEART_RATE)) {
            safeRead("heart_rate") {
                val cur = cursorFor("activity")
                val recs = readAll(client, HeartRateRecord::class, fullWindow)
                var count = 0
                for (r in recs) {
                    for (s in r.samples) {
                        val bpm = s.beatsPerMinute.toInt()
                        if (bpm !in 25..245) continue
                        val ts = s.time.toEpochMilli()
                        count++
                        if (ts >= latestHrTs) { latestHrTs = ts; latestHr = bpm }
                        if (!respectCursors || ts > cur) {
                            addSample(
                                "activity",
                                ts,
                                JSONObject().apply {
                                    put("ts", ts)
                                    put("steps", 0)
                                    put("heart_rate", bpm)
                                    put("kind", "ACTIVITY")
                                    put("raw_kind", 1)
                                    put("raw_intensity", 0)
                                    put("intensity", 0.0)
                                }
                            )
                        }
                    }
                }
                categoryCounts[HcCategory.HEART_RATE.id] = count
                latestHr?.let { categoryLatest[HcCategory.HEART_RATE.id] = "$it bpm" }
            }
        }

        // 3. Resting Heart Rate -> heart_rate_resting
        if (hasAccess(HcCategory.RESTING_HR)) {
            safeRead("resting_hr") {
                val cur = cursorFor("heart_rate_resting")
                val recs = readAll(client, RestingHeartRateRecord::class, fullWindow)
                categoryCounts[HcCategory.RESTING_HR.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val bpm = r.beatsPerMinute.toInt()
                    if (ts >= latestRestingHrTs) { latestRestingHrTs = ts; latestRestingHr = bpm }
                    if (!respectCursors || ts > cur) {
                        addSample("heart_rate_resting", ts, JSONObject().put("ts", ts).put("bpm", bpm))
                    }
                }
                latestRestingHr?.let { categoryLatest[HcCategory.RESTING_HR.id] = "$it bpm" }
            }
        }

        // 4. HRV -> hrv_values
        if (hasAccess(HcCategory.HRV)) {
            safeRead("hrv") {
                val cur = cursorFor("hrv_values")
                val recs = readAll(client, HeartRateVariabilityRmssdRecord::class, fullWindow)
                categoryCounts[HcCategory.HRV.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val ms = r.heartRateVariabilityMillis
                    if (ts >= latestHrvTs) { latestHrvTs = ts; latestHrv = ms }
                    if (!respectCursors || ts > cur) {
                        addSample("hrv_values", ts, JSONObject().put("ts", ts).put("rmssd_ms", round1(ms)))
                    }
                }
                latestHrv?.let { categoryLatest[HcCategory.HRV.id] = "${it.roundToInt()} ms" }
            }
        }

        // 5. SpO2 -> spo2
        if (hasAccess(HcCategory.SPO2)) {
            safeRead("spo2") {
                val cur = cursorFor("spo2")
                val recs = readAll(client, OxygenSaturationRecord::class, fullWindow)
                categoryCounts[HcCategory.SPO2.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val pct = r.percentage.value.roundToInt().coerceIn(1, 100)
                    if (ts >= latestSpo2Ts) { latestSpo2Ts = ts; latestSpo2 = pct }
                    if (!respectCursors || ts > cur) {
                        addSample("spo2", ts, JSONObject().put("ts", ts).put("percent", pct))
                    }
                }
                latestSpo2?.let { categoryLatest[HcCategory.SPO2.id] = "$it%" }
            }
        }

        // 6. Respiratory Rate -> respiratory_rate
        if (hasAccess(HcCategory.RESPIRATORY)) {
            safeRead("respiratory") {
                val cur = cursorFor("respiratory_rate")
                val recs = readAll(client, RespiratoryRateRecord::class, fullWindow)
                categoryCounts[HcCategory.RESPIRATORY.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val rate = r.rate
                    if (ts >= latestRespTs) { latestRespTs = ts; latestResp = rate }
                    if (!respectCursors || ts > cur) {
                        addSample("respiratory_rate", ts, JSONObject().put("ts", ts).put("breaths_per_min", round1(rate)))
                    }
                }
                latestResp?.let { categoryLatest[HcCategory.RESPIRATORY.id] = String.format(Locale.US, "%.1f br/m", it) }
            }
        }

        // 7. Skin Temperature -> temperature (skin)
        if (hasAccess(HcCategory.SKIN_TEMP)) {
            safeRead("skin_temp") {
                val cur = cursorFor("temperature")
                val recs = readAll(client, SkinTemperatureRecord::class, fullWindow)
                var count = 0
                var lastSkin: Double? = null
                for (r in recs) {
                    val baseC = r.baseline?.inCelsius
                    if (r.deltas.isNotEmpty() && baseC != null) {
                        for (d in r.deltas) {
                            val ts = d.time.toEpochMilli()
                            val c = baseC + d.delta.inCelsius
                            count++
                            lastSkin = c
                            if (ts >= latestTempTs) { latestTempTs = ts; latestTemp = c; latestTempType = "skin" }
                            if (!respectCursors || ts > cur) {
                                addSample(
                                    "temperature", ts,
                                    JSONObject().put("ts", ts).put("celsius", round2(c)).put("temp_type", "skin").put("location", r.measurementLocation)
                                )
                            }
                        }
                    } else if (baseC != null) {
                        val ts = r.endTime.toEpochMilli()
                        count++
                        lastSkin = baseC
                        if (ts >= latestTempTs) { latestTempTs = ts; latestTemp = baseC; latestTempType = "skin" }
                        if (!respectCursors || ts > cur) {
                            addSample(
                                "temperature", ts,
                                JSONObject().put("ts", ts).put("celsius", round2(baseC)).put("temp_type", "skin").put("location", r.measurementLocation)
                            )
                        }
                    }
                }
                categoryCounts[HcCategory.SKIN_TEMP.id] = count
                lastSkin?.let { categoryLatest[HcCategory.SKIN_TEMP.id] = String.format(Locale.US, "%.1f °C", it) }
            }
        }

        // 8. Body Temperature -> temperature (body)
        if (hasAccess(HcCategory.BODY_TEMP)) {
            safeRead("body_temp") {
                val cur = cursorFor("temperature")
                val recs = readAll(client, BodyTemperatureRecord::class, fullWindow)
                categoryCounts[HcCategory.BODY_TEMP.id] = recs.size
                var lastBody: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val c = r.temperature.inCelsius
                    lastBody = c
                    if (ts >= latestTempTs) { latestTempTs = ts; latestTemp = c; latestTempType = "body" }
                    if (!respectCursors || ts > cur) {
                        addSample(
                            "temperature", ts,
                            JSONObject().put("ts", ts).put("celsius", round2(c)).put("temp_type", "body").put("location", r.measurementLocation)
                        )
                    }
                }
                lastBody?.let { categoryLatest[HcCategory.BODY_TEMP.id] = String.format(Locale.US, "%.1f °C", it) }
            }
        }

        // 9. Basal Body Temperature -> temperature (basal)
        if (hasAccess(HcCategory.BASAL_BODY_TEMP)) {
            safeRead("basal_body_temp") {
                val cur = cursorFor("temperature")
                val recs = readAll(client, BasalBodyTemperatureRecord::class, extendedWindow)
                categoryCounts[HcCategory.BASAL_BODY_TEMP.id] = recs.size
                var lastBasal: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val c = r.temperature.inCelsius
                    lastBasal = c
                    if (ts >= latestTempTs) { latestTempTs = ts; latestTemp = c; latestTempType = "basal" }
                    if (!respectCursors || ts > cur) {
                        addSample(
                            "temperature", ts,
                            JSONObject().put("ts", ts).put("celsius", round2(c)).put("temp_type", "basal").put("location", r.measurementLocation)
                        )
                    }
                }
                lastBasal?.let { categoryLatest[HcCategory.BASAL_BODY_TEMP.id] = String.format(Locale.US, "%.2f °C", it) }
            }
        }

        // 10. Blood Pressure -> blood_pressure
        if (hasAccess(HcCategory.BLOOD_PRESSURE)) {
            safeRead("blood_pressure") {
                val cur = cursorFor("blood_pressure")
                val recs = readAll(client, BloodPressureRecord::class, extendedWindow)
                categoryCounts[HcCategory.BLOOD_PRESSURE.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val sys = r.systolic.inMillimetersOfMercury.roundToInt()
                    val dia = r.diastolic.inMillimetersOfMercury.roundToInt()
                    if (ts >= latestBpTs) { latestBpTs = ts; latestBpSys = sys; latestBpDia = dia }
                    if (!respectCursors || ts > cur) {
                        addSample("blood_pressure", ts, JSONObject().put("ts", ts).put("systolic", sys).put("diastolic", dia))
                    }
                }
                if (latestBpSys != null && latestBpDia != null) {
                    categoryLatest[HcCategory.BLOOD_PRESSURE.id] = "$latestBpSys/$latestBpDia"
                }
            }
        }

        // 11. Blood Glucose -> metrics
        if (hasAccess(HcCategory.BLOOD_GLUCOSE)) {
            safeRead("blood_glucose") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, BloodGlucoseRecord::class, extendedWindow)
                categoryCounts[HcCategory.BLOOD_GLUCOSE.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val mmol = r.level.inMillimolesPerLiter
                    if (ts >= latestGlucoseTs) { latestGlucoseTs = ts; latestGlucose = mmol }
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_blood_glucose", "Blood Glucose", ts, round2(mmol), "mmol/L") {
                            put("mg_dl", round1(r.level.inMilligramsPerDeciliter))
                            put("meal_type", r.mealType)
                            put("relation_to_meal", r.relationToMeal)
                            put("specimen_source", r.specimenSource)
                        }
                    }
                }
                latestGlucose?.let { categoryLatest[HcCategory.BLOOD_GLUCOSE.id] = String.format(Locale.US, "%.1f mmol/L", it) }
            }
        }

        // 12. Sleep Sessions -> sleep_sessions
        if (hasAccess(HcCategory.SLEEP)) {
            safeRead("sleep") {
                val sleepWindow = TimeRangeFilter.between(
                    Instant.ofEpochMilli(minOf(defaultFromMs, nowMs - 72L * 3_600_000L)),
                    nowInstant,
                )
                val recs = readAll(client, SleepSessionRecord::class, sleepWindow)
                categoryCounts[HcCategory.SLEEP.id] = recs.size
                val cur = cursorFor("sleep_sessions")
                val overlapStart = if (cur > 0L) cur - 12L * 3_600_000L else 0L
                for (r in recs) {
                    val startMs = r.startTime.toEpochMilli()
                    val endMs = r.endTime.toEpochMilli()
                    var deepMs = 0L; var lightMs = 0L; var remMs = 0L; var awakeMs = 0L
                    val stagesArr = JSONArray()
                    for (st in r.stages) {
                        val sStart = st.startTime.toEpochMilli()
                        val sEnd = st.endTime.toEpochMilli()
                        val dur = (sEnd - sStart).coerceAtLeast(0L)
                        val kind = when (st.stage) {
                            SleepSessionRecord.STAGE_TYPE_DEEP -> { deepMs += dur; "DEEP_SLEEP" }
                            SleepSessionRecord.STAGE_TYPE_LIGHT, SleepSessionRecord.STAGE_TYPE_SLEEPING -> { lightMs += dur; "LIGHT_SLEEP" }
                            SleepSessionRecord.STAGE_TYPE_REM -> { remMs += dur; "REM_SLEEP" }
                            SleepSessionRecord.STAGE_TYPE_AWAKE,
                            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> { awakeMs += dur; "AWAKE_SLEEP" }
                            else -> { lightMs += dur; "LIGHT_SLEEP" }
                        }
                        stagesArr.put(JSONObject().put("kind", kind).put("start_ts", sStart).put("end_ts", sEnd).put("duration_ms", dur))
                    }
                    val totalSleepMs = if (deepMs + lightMs + remMs > 0L) deepMs + lightMs + remMs else (endMs - startMs - awakeMs).coerceAtLeast(0L)
                    val sSummary = SleepSummary(startMs, endMs, totalSleepMs, deepMs, lightMs, remMs, awakeMs)
                    if (lastSleep == null || endMs >= lastSleep.endTs) lastSleep = sSummary
                    if (!respectCursors || endMs > overlapStart) {
                        addSample(
                            "sleep_sessions", endMs,
                            JSONObject().apply {
                                put("ts", startMs)
                                put("start_ts", startMs)
                                put("end_ts", endMs)
                                put("total_ms", totalSleepMs)
                                put("deep_ms", deepMs)
                                put("light_ms", lightMs)
                                put("rem_ms", remMs)
                                put("awake_ms", awakeMs)
                                put("stages", stagesArr)
                            }
                        )
                    }
                }
                lastSleep?.let {
                    val m = (it.totalMs / 60_000L).toInt()
                    categoryLatest[HcCategory.SLEEP.id] = "${m / 60}h ${m % 60}m"
                }
            }
        }

        // 13. Mindfulness -> metrics
        if (hasAccess(HcCategory.MINDFULNESS)) {
            safeRead("mindfulness") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, MindfulnessSessionRecord::class, fullWindow)
                categoryCounts[HcCategory.MINDFULNESS.id] = recs.size
                var lastMin: Int? = null
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val mins = ((r.endTime.toEpochMilli() - r.startTime.toEpochMilli()).coerceAtLeast(0L) / 60_000.0)
                    lastMin = mins.roundToInt()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_mindfulness", r.title?.ifBlank { "Mindfulness" } ?: "Mindfulness", ts, round1(mins), "min") {
                            put("start_ts", r.startTime.toEpochMilli())
                            put("session_type", r.mindfulnessSessionType)
                        }
                    }
                }
                lastMin?.let { categoryLatest[HcCategory.MINDFULNESS.id] = "$it min" }
            }
        }

        // 14. Active Calories -> metrics + activity
        if (hasAccess(HcCategory.ACTIVE_CALORIES)) {
            safeRead("active_calories") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, ActiveCaloriesBurnedRecord::class, fullWindow)
                categoryCounts[HcCategory.ACTIVE_CALORIES.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val kcal = r.energy.inKilocalories
                    if (kcal > 0 && (!respectCursors || ts > cur)) {
                        addMetric("hc_active_calories", "Active Calories", ts, round1(kcal), "kcal")
                    }
                }
            }
        }

        // 15. Total Calories -> metrics
        if (hasAccess(HcCategory.TOTAL_CALORIES)) {
            safeRead("total_calories") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, TotalCaloriesBurnedRecord::class, fullWindow)
                categoryCounts[HcCategory.TOTAL_CALORIES.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val kcal = r.energy.inKilocalories
                    if (kcal > 0 && (!respectCursors || ts > cur)) {
                        addMetric("hc_total_calories", "Total Calories", ts, round1(kcal), "kcal")
                    }
                }
            }
        }

        // 16. Distance -> metrics
        if (hasAccess(HcCategory.DISTANCE)) {
            safeRead("distance") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, DistanceRecord::class, fullWindow)
                categoryCounts[HcCategory.DISTANCE.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val m = r.distance.inMeters
                    if (m > 0 && (!respectCursors || ts > cur)) {
                        addMetric("hc_distance", "Distance", ts, round1(m), "m")
                    }
                }
            }
        }

        // 17. Elevation Gained -> altitude
        if (hasAccess(HcCategory.ELEVATION)) {
            safeRead("elevation") {
                val cur = cursorFor("altitude")
                val recs = readAll(client, ElevationGainedRecord::class, fullWindow)
                categoryCounts[HcCategory.ELEVATION.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val m = r.elevation.inMeters
                    if (!respectCursors || ts > cur) {
                        addSample("altitude", ts, JSONObject().put("ts", ts).put("altitude_m", round1(m)))
                    }
                }
            }
        }

        // 18. Floors Climbed -> metrics
        if (hasAccess(HcCategory.FLOORS)) {
            safeRead("floors") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, FloorsClimbedRecord::class, fullWindow)
                categoryCounts[HcCategory.FLOORS.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    if (r.floors > 0 && (!respectCursors || ts > cur)) {
                        addMetric("hc_floors", "Floors Climbed", ts, round1(r.floors), "floors")
                    }
                }
            }
        }

        // 19. Steps Cadence -> metrics
        if (hasAccess(HcCategory.STEPS_CADENCE)) {
            safeRead("steps_cadence") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, StepsCadenceRecord::class, fullWindow)
                var count = 0
                var lastCadence: Double? = null
                for (r in recs) {
                    for (s in r.samples) {
                        val ts = s.time.toEpochMilli()
                        count++
                        lastCadence = s.rate
                        if (!respectCursors || ts > cur) {
                            addMetric("hc_steps_cadence", "Steps Cadence", ts, round1(s.rate), "spm")
                        }
                    }
                }
                categoryCounts[HcCategory.STEPS_CADENCE.id] = count
                lastCadence?.let { categoryLatest[HcCategory.STEPS_CADENCE.id] = "${it.roundToInt()} spm" }
            }
        }

        // 20. Speed -> metrics
        if (hasAccess(HcCategory.SPEED)) {
            safeRead("speed") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, SpeedRecord::class, fullWindow)
                var count = 0
                var lastKmh: Double? = null
                for (r in recs) {
                    for (s in r.samples) {
                        val ts = s.time.toEpochMilli()
                        val kmh = s.speed.inKilometersPerHour
                        count++
                        lastKmh = kmh
                        if (!respectCursors || ts > cur) {
                            addMetric("hc_speed", "Speed", ts, round2(kmh), "km/h")
                        }
                    }
                }
                categoryCounts[HcCategory.SPEED.id] = count
                lastKmh?.let { categoryLatest[HcCategory.SPEED.id] = String.format(Locale.US, "%.1f km/h", it) }
            }
        }

        // 21. Power -> metrics
        if (hasAccess(HcCategory.POWER)) {
            safeRead("power") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, PowerRecord::class, fullWindow)
                var count = 0
                var lastW: Double? = null
                for (r in recs) {
                    for (s in r.samples) {
                        val ts = s.time.toEpochMilli()
                        val w = s.power.inWatts
                        count++
                        lastW = w
                        if (!respectCursors || ts > cur) {
                            addMetric("hc_power", "Power", ts, round1(w), "W")
                        }
                    }
                }
                categoryCounts[HcCategory.POWER.id] = count
                lastW?.let { categoryLatest[HcCategory.POWER.id] = "${it.roundToInt()} W" }
            }
        }

        // 22. Cycling Cadence -> metrics
        if (hasAccess(HcCategory.CYCLING_CADENCE)) {
            safeRead("cycling_cadence") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, CyclingPedalingCadenceRecord::class, fullWindow)
                var count = 0
                var lastRpm: Double? = null
                for (r in recs) {
                    for (s in r.samples) {
                        val ts = s.time.toEpochMilli()
                        count++
                        lastRpm = s.revolutionsPerMinute
                        if (!respectCursors || ts > cur) {
                            addMetric("hc_cycling_cadence", "Cycling Cadence", ts, round1(s.revolutionsPerMinute), "rpm")
                        }
                    }
                }
                categoryCounts[HcCategory.CYCLING_CADENCE.id] = count
                lastRpm?.let { categoryLatest[HcCategory.CYCLING_CADENCE.id] = "${it.roundToInt()} rpm" }
            }
        }

        // 23. VO2 Max -> vo2max
        if (hasAccess(HcCategory.VO2_MAX)) {
            safeRead("vo2_max") {
                val cur = cursorFor("vo2max")
                val recs = readAll(client, Vo2MaxRecord::class, extendedWindow)
                categoryCounts[HcCategory.VO2_MAX.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val v = r.vo2MillilitersPerMinuteKilogram
                    if (ts >= latestVo2Ts) { latestVo2Ts = ts; latestVo2 = v }
                    if (!respectCursors || ts > cur) {
                        addSample("vo2max", ts, JSONObject().put("ts", ts).put("value", round1(v)).put("type", r.measurementMethod))
                    }
                }
                latestVo2?.let { categoryLatest[HcCategory.VO2_MAX.id] = String.format(Locale.US, "%.1f", it) }
            }
        }

        // 24. Wheelchair Pushes -> metrics
        if (hasAccess(HcCategory.WHEELCHAIR_PUSHES)) {
            safeRead("wheelchair_pushes") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, WheelchairPushesRecord::class, fullWindow)
                categoryCounts[HcCategory.WHEELCHAIR_PUSHES.id] = recs.size
                var totalPushes = 0L
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    totalPushes += r.count
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_wheelchair_pushes", "Wheelchair Pushes", ts, r.count.toDouble(), "pushes")
                    }
                }
                if (totalPushes > 0) categoryLatest[HcCategory.WHEELCHAIR_PUSHES.id] = "$totalPushes"
            }
        }

        // 25. Exercise Sessions -> workouts (with optional GPS route)
        if (hasAccess(HcCategory.WORKOUTS)) {
            safeRead("workouts") {
                val cur = cursorFor("workouts")
                val recs = readAll(client, ExerciseSessionRecord::class, fullWindow)
                workoutsCount = recs.size
                categoryCounts[HcCategory.WORKOUTS.id] = recs.size
                for (r in recs) {
                    val startMs = r.startTime.toEpochMilli()
                    val endMs = r.endTime.toEpochMilli()
                    val durMs = (endMs - startMs).coerceAtLeast(0L)
                    val title = r.title?.takeIf { it.isNotBlank() } ?: exerciseTypeName(r.exerciseType)
                    lastWorkoutTitle = title
                    lastWorkoutDurationMin = (durMs / 60_000L).toInt()
                    if (!respectCursors || endMs > cur) {
                        val routePts = JSONArray()
                        val routeRes = r.exerciseRouteResult
                        if (routeRes is ExerciseRouteResult.Data) {
                            for (loc in routeRes.exerciseRoute.route) {
                                routePts.put(
                                    JSONObject().apply {
                                        put("ts", loc.time.toEpochMilli())
                                        put("lat", loc.latitude)
                                        put("lon", loc.longitude)
                                        loc.altitude?.let { put("alt", round1(it.inMeters)) }
                                    }
                                )
                            }
                        }
                        addSample(
                            "workouts", endMs,
                            JSONObject().apply {
                                put("id", r.metadata.id)
                                put("ts", startMs)
                                put("start_ts", startMs)
                                put("end_ts", endMs)
                                put("duration_ms", durMs)
                                put("activity_kind", r.exerciseType)
                                put("activity_kind_name", exerciseTypeName(r.exerciseType))
                                put("name", title)
                                put("summary_json", JSONObject().put("notes", r.notes ?: "").put("laps", r.laps.size).put("segments", r.segments.size))
                                if (routePts.length() > 0) put("track_points", routePts)
                            }
                        )
                    }
                }
                lastWorkoutTitle?.let {
                    categoryLatest[HcCategory.WORKOUTS.id] = "$it · ${lastWorkoutDurationMin ?: 0}m"
                }
            }
        }

        // 26. Planned Workouts -> metrics
        if (hasAccess(HcCategory.PLANNED_WORKOUTS)) {
            safeRead("planned_workouts") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, PlannedExerciseSessionRecord::class, fullWindow)
                categoryCounts[HcCategory.PLANNED_WORKOUTS.id] = recs.size
                for (r in recs) {
                    val ts = r.startTime.toEpochMilli()
                    val durMin = ((r.endTime.toEpochMilli() - ts).coerceAtLeast(0L) / 60_000.0)
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_planned_workout", r.title ?: exerciseTypeName(r.exerciseType), ts, round1(durMin), "min") {
                            put("exercise_type", r.exerciseType)
                            put("blocks", r.blocks.size)
                        }
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.PLANNED_WORKOUTS.id] = "${recs.size} plans"
            }
        }

        // 27. Weight -> weight
        if (hasAccess(HcCategory.WEIGHT)) {
            safeRead("weight") {
                val cur = cursorFor("weight")
                val recs = readAll(client, WeightRecord::class, extendedWindow)
                categoryCounts[HcCategory.WEIGHT.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val kg = r.weight.inKilograms
                    if (ts >= latestWeightTs) { latestWeightTs = ts; latestWeight = kg }
                    if (!respectCursors || ts > cur) {
                        addSample("weight", ts, JSONObject().put("ts", ts).put("weight_kg", round1(kg)))
                    }
                }
                latestWeight?.let { categoryLatest[HcCategory.WEIGHT.id] = String.format(Locale.US, "%.1f kg", it) }
            }
        }

        // 28. Height -> metrics
        if (hasAccess(HcCategory.HEIGHT)) {
            safeRead("height") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, HeightRecord::class, extendedWindow)
                categoryCounts[HcCategory.HEIGHT.id] = recs.size
                var lastCm: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val cm = r.height.inMeters * 100.0
                    lastCm = cm
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_height", "Height", ts, round1(cm), "cm")
                    }
                }
                lastCm?.let { categoryLatest[HcCategory.HEIGHT.id] = String.format(Locale.US, "%.0f cm", it) }
            }
        }

        // 29. Body Fat -> metrics
        if (hasAccess(HcCategory.BODY_FAT)) {
            safeRead("body_fat") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, BodyFatRecord::class, extendedWindow)
                categoryCounts[HcCategory.BODY_FAT.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val pct = r.percentage.value
                    if (ts >= latestBodyFatTs) { latestBodyFatTs = ts; latestBodyFat = pct }
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_body_fat", "Body Fat", ts, round1(pct), "%")
                    }
                }
                latestBodyFat?.let { categoryLatest[HcCategory.BODY_FAT.id] = String.format(Locale.US, "%.1f%%", it) }
            }
        }

        // 30. Lean Body Mass -> metrics
        if (hasAccess(HcCategory.LEAN_BODY_MASS)) {
            safeRead("lean_body_mass") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, LeanBodyMassRecord::class, extendedWindow)
                categoryCounts[HcCategory.LEAN_BODY_MASS.id] = recs.size
                var lastKg: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val kg = r.mass.inKilograms
                    lastKg = kg
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_lean_body_mass", "Lean Body Mass", ts, round1(kg), "kg")
                    }
                }
                lastKg?.let { categoryLatest[HcCategory.LEAN_BODY_MASS.id] = String.format(Locale.US, "%.1f kg", it) }
            }
        }

        // 31. Body Water Mass -> metrics
        if (hasAccess(HcCategory.BODY_WATER)) {
            safeRead("body_water") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, BodyWaterMassRecord::class, extendedWindow)
                categoryCounts[HcCategory.BODY_WATER.id] = recs.size
                var lastKg: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val kg = r.mass.inKilograms
                    lastKg = kg
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_body_water_mass", "Body Water Mass", ts, round1(kg), "kg")
                    }
                }
                lastKg?.let { categoryLatest[HcCategory.BODY_WATER.id] = String.format(Locale.US, "%.1f kg", it) }
            }
        }

        // 32. Bone Mass -> metrics
        if (hasAccess(HcCategory.BONE_MASS)) {
            safeRead("bone_mass") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, BoneMassRecord::class, extendedWindow)
                categoryCounts[HcCategory.BONE_MASS.id] = recs.size
                var lastKg: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val kg = r.mass.inKilograms
                    lastKg = kg
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_bone_mass", "Bone Mass", ts, round2(kg), "kg")
                    }
                }
                lastKg?.let { categoryLatest[HcCategory.BONE_MASS.id] = String.format(Locale.US, "%.2f kg", it) }
            }
        }

        // 33. Basal Metabolic Rate -> metrics
        if (hasAccess(HcCategory.BMR)) {
            safeRead("bmr") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, BasalMetabolicRateRecord::class, extendedWindow)
                categoryCounts[HcCategory.BMR.id] = recs.size
                var lastKcal: Double? = null
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    val kcalDay = r.basalMetabolicRate.inKilocaloriesPerDay
                    lastKcal = kcalDay
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_bmr", "Basal Metabolic Rate", ts, round1(kcalDay), "kcal/day")
                    }
                }
                lastKcal?.let { categoryLatest[HcCategory.BMR.id] = "${it.roundToInt()} kcal/d" }
            }
        }

        // 34. Hydration -> hydration
        if (hasAccess(HcCategory.HYDRATION)) {
            safeRead("hydration") {
                val cur = cursorFor("hydration")
                val recs = readAll(client, HydrationRecord::class, fullWindow)
                categoryCounts[HcCategory.HYDRATION.id] = recs.size
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val ml = r.volume.inMilliliters.roundToInt()
                    if (ml > 0 && (!respectCursors || ts > cur)) {
                        addSample("hydration", ts, JSONObject().put("ts", ts).put("day", todayStr).put("volume_ml", ml))
                    }
                }
            }
        }

        // 35. Nutrition -> metrics
        if (hasAccess(HcCategory.NUTRITION)) {
            safeRead("nutrition") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, NutritionRecord::class, fullWindow)
                categoryCounts[HcCategory.NUTRITION.id] = recs.size
                var totalKcal = 0.0
                for (r in recs) {
                    val ts = r.endTime.toEpochMilli()
                    val kcal = r.energy?.inKilocalories ?: 0.0
                    totalKcal += kcal
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_nutrition", r.name?.ifBlank { "Meal" } ?: "Meal", ts, round1(kcal), "kcal") {
                            put("meal_type", r.mealType)
                            r.protein?.let { put("protein_g", round1(it.inGrams)) }
                            r.totalCarbohydrate?.let { put("carbs_g", round1(it.inGrams)) }
                            r.totalFat?.let { put("fat_g", round1(it.inGrams)) }
                            r.sugar?.let { put("sugar_g", round1(it.inGrams)) }
                            r.dietaryFiber?.let { put("fiber_g", round1(it.inGrams)) }
                            r.caffeine?.let { put("caffeine_mg", round1(it.inMilligrams)) }
                            r.sodium?.let { put("sodium_mg", round1(it.inMilligrams)) }
                        }
                    }
                }
                if (totalKcal > 0) categoryLatest[HcCategory.NUTRITION.id] = "${totalKcal.roundToInt()} kcal"
            }
        }

        // 36. Menstruation Flow -> metrics
        if (hasAccess(HcCategory.MENSTRUATION_FLOW)) {
            safeRead("menstruation_flow") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, MenstruationFlowRecord::class, extendedWindow)
                categoryCounts[HcCategory.MENSTRUATION_FLOW.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_menstruation_flow", "Menstruation Flow", ts, r.flow.toDouble(), "level")
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.MENSTRUATION_FLOW.id] = "${recs.size} logs"
            }
        }

        // 37. Menstruation Period -> metrics
        if (hasAccess(HcCategory.MENSTRUATION_PERIOD)) {
            safeRead("menstruation_period") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, MenstruationPeriodRecord::class, extendedWindow)
                categoryCounts[HcCategory.MENSTRUATION_PERIOD.id] = recs.size
                for (r in recs) {
                    val ts = r.startTime.toEpochMilli()
                    val days = ((r.endTime.toEpochMilli() - ts).coerceAtLeast(0L) / 86_400_000.0)
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_menstruation_period", "Menstruation Period", ts, round1(days), "days") {
                            put("end_ts", r.endTime.toEpochMilli())
                        }
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.MENSTRUATION_PERIOD.id] = "${recs.size} periods"
            }
        }

        // 38. Ovulation Test -> metrics
        if (hasAccess(HcCategory.OVULATION_TEST)) {
            safeRead("ovulation_test") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, OvulationTestRecord::class, extendedWindow)
                categoryCounts[HcCategory.OVULATION_TEST.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_ovulation_test", "Ovulation Test", ts, r.result.toDouble(), "code")
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.OVULATION_TEST.id] = "${recs.size} tests"
            }
        }

        // 39. Cervical Mucus -> metrics
        if (hasAccess(HcCategory.CERVICAL_MUCUS)) {
            safeRead("cervical_mucus") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, CervicalMucusRecord::class, extendedWindow)
                categoryCounts[HcCategory.CERVICAL_MUCUS.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_cervical_mucus", "Cervical Mucus", ts, r.appearance.toDouble(), "code") {
                            put("sensation", r.sensation)
                        }
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.CERVICAL_MUCUS.id] = "${recs.size} logs"
            }
        }

        // 40. Intermenstrual Bleeding -> metrics
        if (hasAccess(HcCategory.INTERMENSTRUAL_BLEEDING)) {
            safeRead("intermenstrual_bleeding") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, IntermenstrualBleedingRecord::class, extendedWindow)
                categoryCounts[HcCategory.INTERMENSTRUAL_BLEEDING.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_intermenstrual_bleeding", "Intermenstrual Bleeding", ts, 1.0, "event")
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.INTERMENSTRUAL_BLEEDING.id] = "${recs.size} events"
            }
        }

        // 41. Sexual Activity -> metrics
        if (hasAccess(HcCategory.SEXUAL_ACTIVITY)) {
            safeRead("sexual_activity") {
                val cur = cursorFor("metrics")
                val recs = readAll(client, SexualActivityRecord::class, extendedWindow)
                categoryCounts[HcCategory.SEXUAL_ACTIVITY.id] = recs.size
                for (r in recs) {
                    val ts = r.time.toEpochMilli()
                    if (!respectCursors || ts > cur) {
                        addMetric("hc_sexual_activity", "Sexual Activity", ts, r.protectionUsed.toDouble(), "code")
                    }
                }
                if (recs.isNotEmpty()) categoryLatest[HcCategory.SEXUAL_ACTIVITY.id] = "${recs.size} logs"
            }
        }

        val summary = HcLatestSummary(
            stepsToday = stepsToday,
            activeCaloriesToday = activeCalToday,
            totalCaloriesToday = totalCalToday,
            distanceMetersToday = distanceMetersToday,
            hydrationMlToday = hydrationMlToday,
            floorsToday = floorsToday,
            elevationMetersToday = elevationMetersToday,
            heartRateBpm = latestHr,
            heartRateTs = latestHrTs,
            restingHrBpm = latestRestingHr,
            restingHrTs = latestRestingHrTs,
            spo2Percent = latestSpo2,
            spo2Ts = latestSpo2Ts,
            hrvRmssdMs = latestHrv,
            hrvTs = latestHrvTs,
            respiratoryRate = latestResp,
            respiratoryTs = latestRespTs,
            tempCelsius = latestTemp,
            tempType = latestTempType,
            tempTs = latestTempTs,
            vo2Max = latestVo2,
            vo2MaxTs = latestVo2Ts,
            weightKg = latestWeight,
            weightTs = latestWeightTs,
            bodyFatPercent = latestBodyFat,
            bodyFatTs = latestBodyFatTs,
            bloodGlucoseMmol = latestGlucose,
            bloodGlucoseTs = latestGlucoseTs,
            bpSystolic = latestBpSys,
            bpDiastolic = latestBpDia,
            bpTs = latestBpTs,
            lastSleep = lastSleep,
            workoutsCount = workoutsCount,
            lastWorkoutTitle = lastWorkoutTitle,
            lastWorkoutDurationMin = lastWorkoutDurationMin,
            categoryCounts = categoryCounts,
            categoryLatestText = categoryLatest,
            readTs = System.currentTimeMillis(),
        )

        return HcCollectionResult(
            summary = summary,
            batches = batches,
            maxTsByType = maxTsByType,
            grantedPermissions = granted,
            unsupportedCategories = unsupported,
            backgroundSupported = bgSupported,
            backgroundGranted = bgGranted,
            historySupported = histSupported,
            historyGranted = histGranted,
        )
    }

    private inline fun safeRead(label: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "Read [$label] skipped: ${e.message}")
        }
    }

    private suspend fun <T : Record> readAll(
        client: HealthConnectClient,
        recordType: KClass<T>,
        timeRange: TimeRangeFilter,
        maxPages: Int = 6,
    ): List<T> {
        val all = mutableListOf<T>()
        var pageToken: String? = null
        var page = 0
        do {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordType,
                    timeRangeFilter = timeRange,
                    pageSize = 500,
                    pageToken = pageToken,
                )
            )
            all.addAll(resp.records)
            pageToken = resp.pageToken
            page++
        } while (!pageToken.isNullOrEmpty() && page < maxPages)
        return all
    }

    private fun exerciseTypeName(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Running"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Strength"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
        else -> "Workout"
    }
}
