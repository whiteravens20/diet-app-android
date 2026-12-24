# R8 rules of the release build. The libraries bring their own rules; these are the app's.

# Hilt's generated builders are marked with Error Prone's @CanIgnoreReturnValue, an annotation
# for the compiler that is not on the runtime classpath and that nothing reads at run time.
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue

# The name of the source file in every class, the same in every build. R8 would write the number of its own map of names
# there, and that changes with the JDK the build runs on while the code does not: F-Droid, which builds the application
# again to compare it, would find another file.
-renamesourcefileattribute SourceFile
