package com.yh.fridgesoksok.service

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.MainActivity
import com.google.firebase.messaging.RemoteMessage
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.di.FcmServiceEntryPoint
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AppFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Logger.d("FCM", "새로운 FCM 토큰 수신") // 토큰 값은 로그에 남기지 않음

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            FcmServiceEntryPoint::class.java
        )

        val updateUserFcmTokenUseCase = entryPoint.updateUserFcmTokenUseCase()
        val updateLocalUserFcmTokenUseCase = entryPoint.updateLocalUserFcmTokenUseCase()
        val loadUserUseCase = entryPoint.loadUserUseCase()

        // 서비스가 먼저 종료돼도 저장이 끝까지 진행되도록 앱 수명의 scope 에서 실행
        entryPoint.applicationScope().launch {
            // 1. FCM 토큰 로컬 저장 (항상 수행)
            updateLocalUserFcmTokenUseCase(token).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val isSuccess = result.data ?: false
                        if (isSuccess) {
                            Logger.d("FCM", "FCM 토큰 로컬 저장 성공")
                        } else {
                            Logger.e("FCM", "FCM 토큰 로컬 저장 실패")
                        }
                    }

                    is Resource.Error -> {
                        Logger.e("FCM", "FCM 토큰 로컬 저장 에러: ${result.message}")
                    }

                    is Resource.Loading -> Unit
                }
            }

            // 2. FCM 토큰 서버 저장 (로그인된 경우만 수행)
            val user = loadUserUseCase()
            if (user.accessToken.isNotBlank() && user.refreshToken.isNotBlank()) {
                Logger.d("FCM", "사용자 로그인 확인됨, 서버에 FCM 토큰 동기화 시도")
                updateUserFcmTokenUseCase(token).collect { result ->
                    when (result) {
                        is Resource.Success -> {
                            val isSuccess = result.data == token
                            if (isSuccess) {
                                Logger.d("FCM", "FCM 토큰 서버 저장 성공")
                            } else {
                                Logger.d("FCM", "FCM 토큰 서버 저장 응답 불일치")
                            }
                        }

                        is Resource.Error -> {
                            Logger.e("FCM", "FCM 토큰 서버 저장 에러: ${result.message}")
                        }

                        is Resource.Loading -> Unit
                    }
                }
            } else {
                Logger.d("FCM", "사용자 미로그인 상태, 서버 동기화 스킵 (로그인 시 자동 동기화됨)")
            }
        }
    }

    /**
     * 앱이 켜져 있을 때(포그라운드) 받은 알림은 시스템이 띄워 주지 않으므로 직접 표시한다.
     * (백그라운드일 때 notification 메시지는 이 함수를 거치지 않고 시스템이 바로 띄움)
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"]
        val body = message.notification?.body ?: message.data["body"]
        if (title.isNullOrBlank() && body.isNullOrBlank()) return

        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) return

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title ?: getString(R.string.app_name))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(message.messageId?.hashCode() ?: System.currentTimeMillis().toInt(), notification)
        } catch (e: SecurityException) {
            Logger.e("FCM", "알림 권한이 없어 표시하지 못함", e)
        }
    }

    companion object {
        /** FridgeApplication 에서 만드는 기본 알림 채널 (manifest 의 default_notification_channel_id 와 같음) */
        const val NOTIFICATION_CHANNEL_ID = "default"
    }
}