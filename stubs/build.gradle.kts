// Compile-only stand-ins for hidden framework classes the engine subclasses.
// They are never packaged: the real classes come from the phone's framework at runtime.
plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
