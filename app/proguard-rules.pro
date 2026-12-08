# release 빌드 R8(난독화·축소) 규칙
# 앱이 깨지면 여기부터 확인: 대부분 Gson 처럼 '이름으로 찾는' 코드가 원인

# Crashlytics 스택트레이스에 줄 번호 유지 (매핑 파일은 Crashlytics 플러그인이 업로드)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keep public class * extends java.lang.Exception

# ---- Gson (2.10 은 자체 규칙이 없음) ----
# 서버 요청/응답 모델: 필드 이름이 JSON 키이므로 이름·필드를 그대로 유지
-keep class com.yh.fridgesoksok.remote.model.** { *; }
# 오프라인 식품 캐시 파일 모델
-keep class com.yh.fridgesoksok.local.model.CachedFood { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod,InnerClasses
# TypeToken 익명 하위 클래스의 제네릭 정보 유지 (RequestHeaderInterceptor)
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ---- Retrofit (자체 규칙 포함, suspend 함수용 보강) ----
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# ---- Kakao SDK (공식 가이드 규칙) ----
-keep class com.kakao.sdk.**.model.* { <fields>; }
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.*
-dontwarn org.openjsse.**

# ---- Naver 로그인 SDK ----
-keep public class com.navercorp.nid.** { *; }
