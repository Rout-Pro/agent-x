# AGENT X — R8 / ProGuard rules for the slim release build (v2.0.1).
#
# What this file does NOT repeat (verified against the real artifacts):
# - Retrofit 2.11.0 ships META-INF/proguard/retrofit2.pro (keeps service
#   interfaces, @retrofit2.http.* methods, signatures, Continuation).
# - Gson 2.11.0 ships META-INF/proguard/gson.pro (keeps Signature,
#   RuntimeVisibleAnnotations, TypeToken, and fields annotated with
#   @SerializedName). NOTE: that rule keeps @SerializedName fields but
#   ALLOWS obfuscation of their names, because Gson reads the annotation
#   value, not the field name. It does NOT protect fields WITHOUT
#   @SerializedName — Gson reads those by their real field name, so the
#   DTO keeps below are load-bearing.
# - Room 2.6.1 ships proguard.txt keeping `* extends RoomDatabase`;
#   entities/DAOs/Converters survive because Room's generated code calls
#   them directly (static references), so no Room rules are needed here.
# - Hilt 2.51.1 ships proguard.txt keeping @EntryPoint classes; OkHttp
#   4.12.0 ships META-INF/proguard/okhttp3.pro; WorkManager, DataStore,
#   Compose and Navigation ship their own consumer rules. No rules for
#   them are duplicated here.
# - No Class.forName / reflection-by-name exists in the app (verified by
#   grep): the only ::class.java uses are Room.databaseBuilder,
#   Retrofit .create() and Gson fromJson — all covered below.
# - No resource is loaded by name (no getIdentifier), so
#   isShrinkResources is safe.
#
# What this file ADDS: the Gson DTO field keeps (section 2) and the
# JNI + entry-point keeps (sections 1 and 3). No blanket
# `-keep class com.gyan.agentx.**` — that would defeat shrinking.

# ---------------------------------------------------------------------------
# 1. On-device inference — net.ladenthin:llama-android:6.0.0 (pure-Java JNI).
# The native layer resolves these classes/methods/fields by name
# (JNI_OnLoad FindClass/GetMethodID/GetFieldID) and Jackson reflects over
# the parameter/response POJOs, so the whole binding must survive
# untouched. The AAR itself ships the same keep in its proguard.txt;
# it is repeated here so the rule is visible in this project.
# ---------------------------------------------------------------------------
-keep class net.ladenthin.llama.** { *; }

# Native method names must survive for JNI registration.
-keepclasseswithmembernames class * {
    native <methods>;
}

# ---------------------------------------------------------------------------
# 2. Gson DTOs — Retrofit request/response models (GsonConverterFactory).
# Gson (de)serializes these by FIELD NAME unless the field carries
# @SerializedName. R8 must not rename or remove their fields, or the
# wire format breaks (e.g. Gemini `contents`/`systemInstruction`,
# OpenAI `max_tokens`/`finish_reason`, Supabase `id`/`name`/`role`).
# Every class listed here was verified to exist in the tree (grep);
# no other class in the app is (de)serialized by Gson. Classes are
# kept with allowshrinking (they are all statically referenced, so they
# stay); only their fields are pinned — methods may still shrink.
# ---------------------------------------------------------------------------
# Generic signatures for List<...> DTO fields (also in gson.pro).
-keepattributes Signature

# Gemini DTOs (app/src/main/java/com/gyan/agentx/ai/GeminiApi.kt)
-keep,allowshrinking class com.gyan.agentx.ai.GeminiPart { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiContent { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiGenerationConfig { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiRequest { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiCandidate { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiUsage { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiResponse { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiModelInfo { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiModelList { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiErrorDetail { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.GeminiErrorBody { <fields>; }

# OpenAI-compatible DTOs (same file, GeminiApi.kt)
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiMessage { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiChatRequest { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiChoice { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiUsage { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiChatResponse { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiModelInfo { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiModelList { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiErrorDetail { <fields>; }
-keep,allowshrinking class com.gyan.agentx.ai.OpenAiErrorBody { <fields>; }

# Supabase DTOs (app/src/main/java/com/gyan/agentx/integrations/supabase/SupabaseApi.kt)
# Some fields carry @SerializedName (owner_id, model_id, created_at, ...);
# those are already safe via gson.pro. The un-annotated fields (id, name,
# role, instructions, email, password, user) are what these keeps protect.
-keep,allowshrinking class com.gyan.agentx.integrations.supabase.SupabaseAuthRequest { <fields>; }
-keep,allowshrinking class com.gyan.agentx.integrations.supabase.SupabaseUser { <fields>; }
-keep,allowshrinking class com.gyan.agentx.integrations.supabase.SupabaseAuthResponse { <fields>; }
-keep,allowshrinking class com.gyan.agentx.integrations.supabase.SupabaseRefreshRequest { <fields>; }
-keep,allowshrinking class com.gyan.agentx.integrations.supabase.SupabaseAgentRow { <fields>; }

# ---------------------------------------------------------------------------
# 3. Manifest entry points. AGP keeps manifest-referenced components
# automatically; these explicit keeps are belt-and-braces so the app
# can never lose its Application class or launcher Activity to shrinking.
# ---------------------------------------------------------------------------
-keep class com.gyan.agentx.AgentXApp { *; }
-keep class com.gyan.agentx.MainActivity { *; }
