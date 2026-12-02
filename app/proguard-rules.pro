# Reglas de R8 para Bijao Clientes (release). Play pide ofuscación ≥ 25 % antes de
# feb-2027; sin R8 estaba en 0 %. La mayoría de librerías traen sus propias reglas
# (kotlinx.serialization, Retrofit 3, OkHttp, Ktor, supabase-kt, Coil, Maps); aquí va
# solo lo que depende de NUESTRO código o que esas reglas no cubren.

# ── Firmas genéricas y anotaciones ───────────────────────────────────────────
# Retrofit lee `Response<Envelope<T>>` de los métodos suspend de ApiService y el
# conversor de kotlinx.serialization busca el serializer por ese tipo genérico: sin
# `Signature` R8 lo borra y las respuestas fallan en tiempo de ejecución.
-keepattributes Signature, InnerClasses, EnclosingMethod, Exceptions
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault

# ── Modelos del backend (kotlinx.serialization) ──────────────────────────────
# Se conservan los serializers generados y el `Companion.serializer()` de cada clase
# @Serializable de la app. Los nombres de las clases sí se ofuscan.
-keepclassmembers @kotlinx.serialization.Serializable class app.bijao.clientes.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.bijao.clientes.**$$serializer { *; }
-keepclasseswithmembers class app.bijao.clientes.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ── Retrofit: la interfaz del API y sus tipos de respuesta ───────────────────
-keep,allowobfuscation,allowshrinking interface app.bijao.clientes.core.network.ApiService
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# ── Ktor (lo usa supabase-kt) ────────────────────────────────────────────────
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**
