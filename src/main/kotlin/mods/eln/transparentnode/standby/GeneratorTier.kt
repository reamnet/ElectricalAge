package mods.eln.transparentnode.standby

import mods.eln.i18n.I18N

/** Explicit appended descriptor IDs; the original small generator remains 124:7. */
enum class GeneratorTier(
    val title: String, val width: Int, val height: Int, val depth: Int, val factor: Int, val subId: Int,
    val diesel: DieselRating? = null
) {
    SMALL(I18N.TR_NAME(I18N.Type.NONE,"Standby Gasoline Generator"),1,1,1,1,7),
    MEDIUM(I18N.TR_NAME(I18N.Type.NONE,"Medium Standby Gasoline Generator"),2,1,1,2,24),
    LARGE(I18N.TR_NAME(I18N.Type.NONE,"Large Standby Gasoline Generator"),2,2,1,4,25),
    EXTRA_LARGE(I18N.TR_NAME(I18N.Type.NONE,"Extra Large Standby Gasoline Generator"),3,2,2,8,26),
    EXTREME(I18N.TR_NAME(I18N.Type.NONE,"Extreme Standby Gasoline Generator"),5,3,3,24,27),
    DIESEL_SMALL(I18N.TR_NAME(I18N.Type.NONE,"Small Diesel Generator"),1,2,3,1,8, DieselRating(8000.0, 8000, .32, "gensetsmall")),
    DIESEL_MEDIUM(I18N.TR_NAME(I18N.Type.NONE,"Medium Diesel Generator"),1,2,3,2,10, DieselRating(18000.0, 16000, .32 * 3.25 / 3.0, "gensetmedium")),
    DIESEL_LARGE(I18N.TR_NAME(I18N.Type.NONE,"Large Diesel Generator"),1,2,3,4,9, DieselRating(32000.0, 32000, .32 * 3.5 / 3.0, "gensetlarge"));

    val lookup get() = ((if (diesel != null) 72 else if (this == SMALL) 124 else 125) shl 6) + subId
    val volts get() = if (diesel == null) 240.0 else 400.0
    val watts get() = diesel?.watts ?: 10_000.0 * factor
    val amps get() = if (diesel == null) 200.0 * factor else watts / volts
    val tankMb get() = diesel?.tankMb ?: 20_000 * factor
    val model get() = diesel?.model ?: if (this == SMALL) "standbygenerator" else "standbygenerator_" + name.lowercase(java.util.Locale.ROOT)
}

data class DieselRating(val watts: Double, val tankMb: Int, val efficiency: Double, val model: String)
