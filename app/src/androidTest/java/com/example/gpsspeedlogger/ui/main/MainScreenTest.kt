package com.example.gpsspeedlogger.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.Test

/** UI smoke test for [com.example.gpsspeedlogger.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun mainScreen_composes() {
    composeTestRule.activityRule.scenario.onActivity { activity ->
      org.maplibre.android.MapLibre.getInstance(activity)
    }
    composeTestRule.setContent { MainScreen() }
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(androidx.compose.ui.test.isRoot())[0].assertExists()
  }
}