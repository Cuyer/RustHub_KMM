package pl.cuyer.rusthub.domain.model

fun Flag?.toDrawable(): Int = toImageResource().drawableResId
