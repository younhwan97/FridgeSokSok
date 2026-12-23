package com.yh.fridgesoksok.presentation.login.comp

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6

@Composable
fun LoginButtons(
    modifier: Modifier = Modifier,
    onLogin: (Channel) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BubbleText()
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.Center) {
            SocialLoginButton(R.drawable.kakao) { onLogin(Channel.KAKAO) }
            Spacer(modifier = Modifier.width(20.dp))
            SocialLoginButton(R.drawable.naver) { onLogin(Channel.NAVER) }
        }
        Spacer(modifier = Modifier.height(46.dp))
        OutlinedGuestLoginButton { onLogin(Channel.GUEST) }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun SocialLoginButton(
    iconResId: Int,
    onClick: () -> Unit
) {
    Button(
        modifier = Modifier.wrapContentSize(),
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.Unspecified
        ),
    ) {
        Image(
            painter = painterResource(id = iconResId),
            contentDescription = null,
            contentScale = ContentScale.None
        )
    }
}

@Composable
fun OutlinedGuestLoginButton(
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(
                width = 1.dp,
                // Was colorScheme.outline (#E7E8EF, 1.2:1 on white): the edge vanished and the
                // only way in without Kakao or Naver read as a disabled button.
                color = CustomGreyColor5,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.login_guest),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = CustomGreyColor6 // was CustomGreyColor5 (#A3A4AF, 2.5:1); #666874 is 5.6:1
        )
    }
}