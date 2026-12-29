package hu.elmdash.obd

// Mode 01 scalar signals. Multi-field replies also keep their original bytes for the opt-in route log.
private enum class Scale { BYTE, WORD, PERCENT, TEMP, RPM, VOLT, FLOW, RATE, TRIM, PRESSURE, TIMING,
    OXYGEN, RAIL, RAIL10, RATIO, EVAP, CAT, ABS_LOAD, INJECTION, EVAP_ABS, SIGNED }

enum class Pid(val code: Int, val size: Int, val unit: String, val intervalMs: Long,
               val title: String, private val scale: Scale, val extended: Boolean = false) {
    LOAD(0x04, 1, "%", 1000, "Motorterhelés", Scale.PERCENT),
    COOLANT(0x05, 1, "°C", 3000, "Hűtőfolyadék", Scale.TEMP),
    MAP(0x0B, 1, "kPa", 1500, "Szívócsőnyomás", Scale.BYTE),
    RPM(0x0C, 2, "rpm", 500, "Fordulatszám", Scale.RPM),
    SPEED(0x0D, 1, "km/h", 500, "Sebesség", Scale.BYTE),
    IAT(0x0F, 1, "°C", 2000, "Beszívott levegő", Scale.TEMP),
    MAF(0x10, 2, "g/s", 700, "Légtömegáram", Scale.FLOW),
    TPS(0x11, 1, "%", 1500, "Fojtószelep", Scale.PERCENT),
    RUN_TIME(0x1F, 2, "s", 2000, "Motor üzemideje", Scale.WORD),
    VOLTAGE(0x42, 2, "V", 3000, "Feszültség", Scale.VOLT),
    FUEL_RATE(0x5E, 2, "l/h", 700, "ECU üzemanyagáram", Scale.RATE),

    // Optional readings are never probed unless advertised by the selected ECU.
    STFT1(0x06, 1, "%", 2200, "Rövid keverékkorrekció · 1", Scale.TRIM, true),
    LTFT1(0x07, 1, "%", 5500, "Hosszú keverékkorrekció · 1", Scale.TRIM, true),
    STFT2(0x08, 1, "%", 2200, "Rövid keverékkorrekció · 2", Scale.TRIM, true),
    LTFT2(0x09, 1, "%", 5500, "Hosszú keverékkorrekció · 2", Scale.TRIM, true),
    FUEL_PRESSURE(0x0A, 1, "kPa", 5500, "Üzemanyagnyomás", Scale.PRESSURE, true),
    TIMING(0x0E, 1, "°", 2200, "Előgyújtás", Scale.TIMING, true),
    O2_1(0x14, 2, "V", 1700, "Lambdaszonda 1", Scale.OXYGEN, true),
    O2_2(0x15, 2, "V", 1700, "Lambdaszonda 2", Scale.OXYGEN, true),
    O2_3(0x16, 2, "V", 1700, "Lambdaszonda 3", Scale.OXYGEN, true),
    O2_4(0x17, 2, "V", 1700, "Lambdaszonda 4", Scale.OXYGEN, true),
    O2_5(0x18, 2, "V", 1700, "Lambdaszonda 5", Scale.OXYGEN, true),
    O2_6(0x19, 2, "V", 1700, "Lambdaszonda 6", Scale.OXYGEN, true),
    O2_7(0x1A, 2, "V", 1700, "Lambdaszonda 7", Scale.OXYGEN, true),
    O2_8(0x1B, 2, "V", 1700, "Lambdaszonda 8", Scale.OXYGEN, true),
    MIL_KM(0x21, 2, "km", 30000, "Táv világító hibajelzővel", Scale.WORD, true),
    RAIL_REL(0x22, 2, "kPa", 5500, "Üzemanyagnyomás a szívócsőhöz képest", Scale.RAIL, true),
    RAIL_GAUGE(0x23, 2, "kPa", 5500, "Befecskendezési nyomás", Scale.RAIL10, true),
    O2_RATIO_1(0x24, 4, "λ", 3000, "Lambda 1 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_2(0x25, 4, "λ", 3000, "Lambda 2 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_3(0x26, 4, "λ", 3000, "Lambda 3 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_4(0x27, 4, "λ", 3000, "Lambda 4 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_5(0x28, 4, "λ", 3000, "Lambda 5 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_6(0x29, 4, "λ", 3000, "Lambda 6 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_7(0x2A, 4, "λ", 3000, "Lambda 7 · feszültségalapú", Scale.RATIO, true),
    O2_RATIO_8(0x2B, 4, "λ", 3000, "Lambda 8 · feszültségalapú", Scale.RATIO, true),
    EGR(0x2C, 1, "%", 5000, "Kért EGR", Scale.PERCENT, true),
    EGR_ERROR(0x2D, 1, "%", 5000, "EGR-eltérés", Scale.TRIM, true),
    PURGE(0x2E, 1, "%", 5000, "Aktívszénszűrő öblítése", Scale.PERCENT, true),
    FUEL_LEVEL(0x2F, 1, "%", 15000, "Mért tankszint", Scale.PERCENT, true),
    WARMUPS(0x30, 1, "db", 15000, "Bemelegedések kódtörlés óta", Scale.BYTE, true),
    BARO(0x33, 1, "kPa", 15000, "Légköri nyomás", Scale.BYTE, true),
    RESET_KM(0x31, 2, "km", 30000, "Távolság kódtörlés óta", Scale.WORD, true),
    EVAP(0x32, 2, "Pa", 5500, "Tankgőznyomás", Scale.EVAP, true),
    O2_CURRENT_RATIO_1(0x34, 4, "λ", 3000, "Lambda 1 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_2(0x35, 4, "λ", 3000, "Lambda 2 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_3(0x36, 4, "λ", 3000, "Lambda 3 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_4(0x37, 4, "λ", 3000, "Lambda 4 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_5(0x38, 4, "λ", 3000, "Lambda 5 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_6(0x39, 4, "λ", 3000, "Lambda 6 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_7(0x3A, 4, "λ", 3000, "Lambda 7 · áramalapú", Scale.RATIO, true),
    O2_CURRENT_RATIO_8(0x3B, 4, "λ", 3000, "Lambda 8 · áramalapú", Scale.RATIO, true),
    CAT_1(0x3C, 2, "°C", 5500, "Katalizátor · 1. hengersor, 1. szonda", Scale.CAT, true),
    CAT_2(0x3D, 2, "°C", 5500, "Katalizátor · 2. hengersor, 1. szonda", Scale.CAT, true),
    CAT_3(0x3E, 2, "°C", 5500, "Katalizátor · 1. hengersor, 2. szonda", Scale.CAT, true),
    CAT_4(0x3F, 2, "°C", 5500, "Katalizátor · 2. hengersor, 2. szonda", Scale.CAT, true),
    ABS_LOAD(0x43, 2, "%", 5500, "Abszolút terhelés", Scale.ABS_LOAD, true),
    MIXTURE(0x44, 2, "λ", 5500, "Kért keverékarány", Scale.RATIO, true),
    REL_TPS(0x45, 1, "%", 5500, "Relatív fojtószelepállás", Scale.PERCENT, true),
    AMBIENT(0x46, 1, "°C", 10000, "Külső hőmérséklet", Scale.TEMP, true),
    TPS_B(0x47, 1, "%", 5500, "Fojtószelep B", Scale.PERCENT, true),
    TPS_C(0x48, 1, "%", 5500, "Fojtószelep C", Scale.PERCENT, true),
    PEDAL_D(0x49, 1, "%", 5500, "Gázpedál D", Scale.PERCENT, true),
    PEDAL_E(0x4A, 1, "%", 5500, "Gázpedál E", Scale.PERCENT, true),
    PEDAL_F(0x4B, 1, "%", 5500, "Gázpedál F", Scale.PERCENT, true),
    CMD_TPS(0x4C, 1, "%", 5500, "Kért fojtószelepállás", Scale.PERCENT, true),
    MIL_TIME(0x4D, 2, "perc", 30000, "Üzemidő világító hibajelzővel", Scale.WORD, true),
    RESET_TIME(0x4E, 2, "perc", 30000, "Üzemidő kódtörlés óta", Scale.WORD, true),
    ETHANOL(0x52, 1, "%", 30000, "Etanoltartalom", Scale.PERCENT, true),
    EVAP_ABS(0x53, 2, "kPa", 5500, "Abszolút tankgőznyomás", Scale.EVAP_ABS, true),
    EVAP_ALT(0x54, 2, "Pa", 5500, "Tankgőznyomás · 54", Scale.SIGNED, true),
    RAIL_ABS(0x59, 2, "kPa", 5500, "Abszolút üzemanyagnyomás", Scale.RAIL10, true),
    REL_PEDAL(0x5A, 1, "%", 5500, "Relatív gázpedálállás", Scale.PERCENT, true),
    OIL_TEMP(0x5C, 1, "°C", 5500, "Olajhőmérséklet", Scale.TEMP, true),
    INJECTION(0x5D, 2, "°", 5500, "Befecskendezés időzítése", Scale.INJECTION, true);

    fun decode(data: List<Int>): Double? {
        if (data.size < size || data.any { it !in 0..255 }) return null
        val a = data[0].toDouble()
        val ab = if (size >= 2) a * 256 + data[1] else a
        return when (scale) {
            Scale.BYTE -> a
            Scale.WORD -> ab
            Scale.PERCENT -> a * 100 / 255
            Scale.TEMP -> a - 40
            Scale.RPM -> ab / 4
            Scale.VOLT -> ab / 1000
            Scale.FLOW -> ab / 100
            Scale.RATE -> ab / 20
            Scale.TRIM -> (a - 128) * 100 / 128
            Scale.PRESSURE -> a * 3
            Scale.TIMING -> a / 2 - 64
            Scale.OXYGEN -> a / 200
            Scale.RAIL -> ab * .079
            Scale.RAIL10 -> ab * 10
            Scale.RATIO -> ab / 32768
            Scale.EVAP -> ab.toInt().toShort() / 4.0
            Scale.CAT -> ab / 10 - 40
            Scale.ABS_LOAD -> ab * 100 / 255
            Scale.INJECTION -> ab / 128 - 210
            Scale.EVAP_ABS -> ab / 200
            Scale.SIGNED -> ab.toInt().toShort().toDouble()
        }
    }
}

enum class Quality { OK, UNSUPPORTED, NO_DATA, ERROR }
data class Reading(val value: Double?, val atMs: Long, val quality: Quality, val source: String = "ECU",
    val lastKnownValue: Double? = value,
    val lastKnownAtMs: Long? = if (value != null && quality == Quality.OK) atMs else null,
    val bytes: List<Int>? = null) {
    fun measuredFresh(nowMs: Long, maxAgeMs: Long = 5_000): Double? =
        value?.takeIf { quality == Quality.OK && nowMs - atMs in 0..maxAgeMs }
    fun fresh(nowMs: Long, maxAgeMs: Long = 10_000): Double? {
        if (quality == Quality.UNSUPPORTED) return null
        val timestamp = if (quality == Quality.OK && value != null) atMs else lastKnownAtMs ?: return null
        return (if (quality == Quality.OK) value else lastKnownValue)?.takeIf { nowMs - timestamp in 0..maxAgeMs }
    }
}

data class Telemetry(val readings: Map<Pid, Reading> = emptyMap(), val ecu: String? = null) {
    fun value(pid: Pid, nowMs: Long): Double? = readings[pid]?.fresh(nowMs)
    fun clearValues(nowMs: Long) = copy(readings = readings.mapValues { (_, reading) ->
        if (reading.quality == Quality.UNSUPPORTED) reading else Reading(null, nowMs, Quality.NO_DATA, reading.source, reading.lastKnownValue)
    })
    fun withLastKnown(previous: Telemetry) = copy(readings = readings.mapValues { (pid, reading) ->
        reading.copy(lastKnownValue = reading.value ?: reading.lastKnownValue ?: previous.readings[pid]?.lastKnownValue,
            lastKnownAtMs = reading.lastKnownAtMs ?: previous.readings[pid]?.lastKnownAtMs)
    })
}
