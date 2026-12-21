package dev.pbaetz.hotspotautomation.domain

/** Reports what a test tells it is missing; everything is in place at first. */
class FakePrerequisites : Prerequisites {
    val missing = mutableSetOf<Prerequisite>()

    override fun missing(): Set<Prerequisite> = missing.toSet()
}
