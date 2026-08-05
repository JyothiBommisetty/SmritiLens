You are contributing to a production Android application.

STRICT RULES

1. Never modify:
- gradle-wrapper.properties
- settings.gradle.kts
- root build.gradle.kts
- gradle.properties
- Kotlin version
- Android Gradle Plugin version
- Compose BOM version
- Java version
- SDK versions

2. Only modify Gradle files if I explicitly request it.

3. Do not introduce placeholder code that does not compile.

4. Every task must end with a successful build.

5. Follow MVVM + Clean Architecture.

6. Keep UI, Domain and Data separated.

7. Never let ViewModels access Room directly.

8. Every database access must go through Repository interfaces.

9. Use Kotlin best practices.

10. Keep code production ready.

11. Explain architectural decisions in comments only when necessary.