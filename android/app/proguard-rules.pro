# ML Kit crea i suoi componenti per riflessione (nomi letti dal manifest): vanno conservati i costruttori vuoti.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }

# NewPipeExtractor esegue il JavaScript di YouTube con Rhino, che usa la riflessione (regole dal README della libreria).
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.jsoup.helper.Re2jRegex**
-dontwarn com.google.re2j.**
