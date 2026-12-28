package dev.pbaetz.hotspotautomation.data

import java.time.LocalTime

/** The kind of a [Moment] without its time of day. Stored by name, so the names must stay the same. */
enum class MomentKind {
    GettingIn,
    GettingOut,
    TimeOfDay;

    /** The [time] only counts for a time of day, and must not be null then. */
    fun at(time: LocalTime?): Moment = when (this) {
        GettingIn -> Moment.GettingIn
        GettingOut -> Moment.GettingOut
        TimeOfDay -> Moment.TimeOfDay(checkNotNull(time))
    }
}

val Moment.kind: MomentKind
    get() = when (this) {
        Moment.GettingIn -> MomentKind.GettingIn
        Moment.GettingOut -> MomentKind.GettingOut
        is Moment.TimeOfDay -> MomentKind.TimeOfDay
    }

/** Null unless this is a time of day. */
val Moment.timeOfDay: LocalTime?
    get() = (this as? Moment.TimeOfDay)?.time
