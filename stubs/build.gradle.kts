// Bara för kompilering: Androids dolda klass PreciseCallState (systemappar får använda den).
// Den riktiga klassen finns i telefonen; den här följer inte med i appen (compileOnly).
plugins { `java-library` }
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
