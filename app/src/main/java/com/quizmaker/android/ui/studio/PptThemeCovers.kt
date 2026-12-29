package com.quizmaker.android.ui.studio

import com.quizmaker.android.repository.newPresentationSlide
import com.quizmaker.android.repository.with
import kotlinx.serialization.json.JsonObject

private val themeTopics = mapOf(
    "chalkboard" to ("The Water Cycle" to "Follow a drop from clouds to rivers"),
    "notebook" to ("Fractions Made Simple" to "Find fractions in everyday life"),
    "science-lab" to ("How Plants Make Food" to "Light, water, and carbon dioxide"),
    "storybook" to ("Once Upon a Time" to "The building blocks of a good story"),
    "atlas" to ("Mapping Our World" to "Continents, oceans, and coordinates"),
    "art-class" to ("Colour Theory" to "Mix colours and build a palette"),
    "math-grid" to ("Patterns in Numbers" to "Predict the next term"),
    "ocean-study" to ("Life Below the Surface" to "Explore a coral reef ecosystem"),
    "sunrise" to ("Energy from the Sun" to "How solar panels produce electricity"),
    "modern-lecture" to ("How We Remember" to "Attention, practice, and sleep"),
    "paper-stack" to ("Write a Strong Argument" to "Claims, reasons, and evidence"),
    "ivy-lecture" to ("The Age of Exploration" to "Routes, trade, and encounters"),
    "minimal-slate" to ("Reading Graphs" to "Find the trend and explain it"),
    "linen-notes" to ("Letters Across Time" to "What personal letters tell historians"),
    "retro-classroom" to ("Simple Machines" to "Levers, pulleys, and inclined planes"),
    "blueprint" to ("Build a Better Bridge" to "Design for load, span, and stability"),
    "circuit-lab" to ("Make a Circuit" to "Connect a battery, switch, and bulb"),
    "data-brief" to ("Our School Travel Survey" to "Turn responses into charts"),
    "spectrum" to ("Inside a Rainbow" to "How light splits into colours"),
    "graphite" to ("Atoms and Elements" to "The building blocks of matter"),
    "field-journal" to ("A Schoolyard Safari" to "Observe, record, and compare species"),
    "evergreen" to ("Environmental Science" to "Ecosystems, human impact, and solutions"),
    "desert-dunes" to ("Living in the Desert" to "How plants and animals adapt"),
    "glacier" to ("Ice That Shapes Land" to "How glaciers move and carve valleys"),
    "rain-garden" to ("Where Rainwater Goes" to "Design a garden that reduces runoff"),
    "archive" to ("Read a Primary Source" to "Clues in a historical photograph"),
    "antiquity" to ("Cities of Ancient Egypt" to "Daily life beside the Nile"),
    "editorial" to ("What Makes News?" to "Explore how headlines frame a story"),
    "literary-review" to ("Reading for Evidence" to "Connect a claim to the text"),
    "museum" to ("Objects Tell Stories" to "Put together a classroom exhibit"),
    "collage" to ("Design a Visual Story" to "Arrange images to guide the eye"),
    "neon-workshop" to ("Plan a Short Film" to "From storyboard to first shot"),
    "pop-studio" to ("How Posters Persuade" to "Colour, type, and a clear call to action"),
    "soft-pastel" to ("Name That Feeling" to "A classroom lesson on emotions"),
    "color-studio" to ("Shape and Composition" to "Balance, contrast, and movement"),
    "executive" to ("Reduce Classroom Waste" to "Present findings and next steps"),
    "training-handout" to ("First Week Toolkit" to "Routines for a new teaching team"),
    "conference" to ("Teach with Local Data" to "Turn neighbourhood observations into lessons"),
    "workshop" to ("Make a Quick Prototype" to "Draft, test, and improve an idea"),
    "project-review" to ("Our School Garden" to "Report what grew and what we learned")
)

internal fun presentationThemeCover(themeId: String): JsonObject {
    val (title, subtitle) = themeTopics[themeId] ?: ("The World Around Us" to "Observe, compare, and explain")
    return newPresentationSlide("cover").with("title", title).with("body", subtitle)
}
