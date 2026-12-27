// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.domain.WeekSummary
import net.whiteravens.dietapp.domain.WeightTrend
import net.whiteravens.dietapp.ui.components.WeekSummaryContent
import net.whiteravens.dietapp.ui.components.WeekSummaryViewModel
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.NumberFormat
import java.time.LocalDate

/** Where the weights lead, as the week in sum says it of somebody who loses weight slowly. */
@RunWith(AndroidJUnit4::class)
class WeekTrendTest {
    @get:Rule
    val compose = createComposeRule()

    private val texts = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @Test
    fun aTargetReachedOutOfSightIsSaidToBeReachedLateAndASmallPaceToAHundredth() {
        val week = WeekSummary(
            from = LocalDate.parse("2026-12-20"),
            to = LocalDate.parse("2026-12-26"),
            counted = 0,
            empty = 7,
            eaten = null,
            target = null,
            withinTarget = 0,
            water = null,
            weight = WeightTrend(kgPerWeek = -0.03, targetKg = 72.0, reachesTargetOn = null, targetOutOfSight = true),
        )
        compose.setContent {
            DietAppTheme {
                Surface {
                    WeekSummaryContent(
                        WeekSummaryViewModel.UiState(profileId = "ada", week = week, loading = false, unit = WeightUnit.KG),
                        weeks = false,
                        onPrevious = {},
                        onNext = {},
                    )
                }
            }
        }

        val pace = NumberFormat.getNumberInstance(texts.configuration.locales[0]).format(0.03)
        compose.onNodeWithText("\u2212$pace", substring = true).assertExists()
        val late = texts.getString(R.string.week_out_of_sight, "\u0000").substringAfter("\u0000")
        compose.onNodeWithText(late, substring = true).assertExists()
    }
}
