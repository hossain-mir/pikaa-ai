package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app display name and core branding strings use Novexa`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Novexa", context.getString(R.string.app_name))

    val brandedStrings = listOf(
      context.getString(R.string.home_composer_placeholder),
      context.getString(R.string.chat_composer_placeholder),
      context.getString(R.string.chat_loading_label),
      context.getString(R.string.chat_sender_ai),
      context.getString(R.string.voice_overlay_title),
      context.getString(R.string.cd_pikaa_emblem)
    )
    brandedStrings.forEach { text ->
      assertTrue("Expected Novexa branding in: $text", text.contains("Novexa"))
      assertFalse("Unexpected legacy branding in: $text", text.contains("pikaa", ignoreCase = true))
    }
  }

  @Test
  fun `official Novexa drawable and adaptive launcher icon mipmaps load cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.novexa_app_icon))
    assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
    assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round))
  }
}
