package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RadioLog Pro", appName)
  }

  @Test
  fun `test grid square formatting and validation`() {
    val helper = com.example.util.LocationHelper

    // Test formatting from various cases
    assertEquals("FN31pr", helper.formatGridSquare("fn31pr"))
    assertEquals("FN31pr", helper.formatGridSquare("FN31PR"))
    assertEquals("FN31pr", helper.formatGridSquare("FN31pr"))
    assertEquals("FN31", helper.formatGridSquare("fn31"))
    assertEquals("FN31", helper.formatGridSquare("FN31"))
    assertEquals("EM48ww", helper.formatGridSquare("em48WW"))
    assertEquals("FN31pr24", helper.formatGridSquare("fn31pr24"))
    assertEquals("FN31pr24", helper.formatGridSquare("FN31PR24"))

    // Test validity
    assertEquals(true, helper.isValidGridSquare("FN31"))
    assertEquals(true, helper.isValidGridSquare("FN31pr"))
    assertEquals(true, helper.isValidGridSquare("FN31pr24"))
    assertEquals(false, helper.isValidGridSquare("FN31PR"))
    assertEquals(false, helper.isValidGridSquare("fn31pr"))
    assertEquals(false, helper.isValidGridSquare("FN3"))
  }
}
