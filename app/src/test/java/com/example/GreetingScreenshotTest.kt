package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.local.ChatMessageEntity
import com.example.ui.components.CommandInputBar
import com.example.ui.components.MessageItem
import com.example.ui.components.PikaaHeader
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PikaaBgDark
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun pikaa_screenshot() {
    composeTestRule.setContent {
      MyApplicationTheme {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .background(PikaaBgDark)
        ) {
          PikaaHeader(
            isListening = false,
            isSpeaking = false,
            onStopSpeaking = {},
            onClearChat = {},
            onOpenSettings = {}
          )
          MessageItem(
            message = ChatMessageEntity(
              sender = ChatMessageEntity.SENDER_PIKAA,
              message = "Salam Sir! Ami Pikaa, apnar personal AI assistant."
            ),
            onReplayAudio = {}
          )
          CommandInputBar(
            text = "",
            onTextChanged = {},
            onSend = {},
            isListening = false,
            onMicClick = {}
          )
        }
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
