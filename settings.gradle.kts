rootProject.name = "3osheet"
include("app")

// Plain "./gradlew" builds the runnable JAR.
gradle.startParameter.let { if (it.taskNames.isEmpty()) it.setTaskNames(listOf(":app:dist")) }
