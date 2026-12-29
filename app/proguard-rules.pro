# Keep ML Kit reflection entry points only (bundled AAR consumer rules handle internals)
-keep class com.google.mlkit.common.internal.** { *; }
-keep class com.google.mlkit.vision.text.** { public *; }
-keep class com.google.mlkit.vision.barcode.** { public *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn javax.annotation.**

# Keep PDFBox Android & BouncyCastle classes invoked reflectively for encrypted PDF unlocking
-keep class com.tom_roush.pdfbox.pdmodel.encryption.** { *; }
-keep class com.tom_roush.pdfbox.pdmodel.PDDocument { public *; }
-keep class com.tom_roush.pdfbox.android.PDFBoxResourceLoader { public *; }
-keep class com.tom_roush.harmony.awt.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn org.apache.commons.logging.**
