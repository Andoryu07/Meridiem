package io.github.andoryu07.meridiem.ui

import androidx.annotation.DrawableRes
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand

@get:DrawableRes
val TimeBand.glyph: Int
    get() = when (this) {
        TimeBand.DAWN -> R.drawable.band_dawn
        TimeBand.MIDDAY -> R.drawable.band_midday
        TimeBand.GOLDEN -> R.drawable.band_golden
        TimeBand.DUSK -> R.drawable.band_dusk
        TimeBand.NIGHT -> R.drawable.band_night
        TimeBand.ANYTIME -> R.drawable.band_anytime
    }

@get:DrawableRes
val TimeBand.tile: Int
    get() = when (this) {
        TimeBand.DAWN -> R.drawable.tile_dawn
        TimeBand.MIDDAY -> R.drawable.tile_midday
        TimeBand.GOLDEN -> R.drawable.tile_golden
        TimeBand.DUSK -> R.drawable.tile_dusk
        TimeBand.NIGHT -> R.drawable.tile_night
        TimeBand.ANYTIME -> R.drawable.tile_anytime
    }

@get:DrawableRes
val TimeBand.card: Int
    get() = when (this) {
        TimeBand.DAWN -> R.drawable.card_dawn
        TimeBand.MIDDAY -> R.drawable.card_midday
        TimeBand.GOLDEN -> R.drawable.card_golden
        TimeBand.DUSK -> R.drawable.card_dusk
        TimeBand.NIGHT -> R.drawable.card_night
        TimeBand.ANYTIME -> R.drawable.card_anytime
    }
