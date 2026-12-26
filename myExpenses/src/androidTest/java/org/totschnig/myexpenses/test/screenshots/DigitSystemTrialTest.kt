package org.totschnig.myexpenses.test.screenshots

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.hasTestTag
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.util.Locale
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.activity.ExpenseEdit
import org.totschnig.myexpenses.activity.PreferenceActivity
import org.totschnig.myexpenses.compose.TestTags
import org.totschnig.myexpenses.model.Money
import org.totschnig.myexpenses.preference.PrefKey
import org.totschnig.myexpenses.provider.KEY_ROWID
import org.totschnig.myexpenses.test.espresso.SettingsTest
import org.totschnig.myexpenses.testutils.BaseMyExpensesTest
import org.totschnig.myexpenses.testutils.withIdAndParent
import org.totschnig.myexpenses.util.distrib.DistributionHelper.versionNumber
import org.totschnig.myexpenses.util.formatMoney

/** Trial only, not part of the change. Expects a device whose language is ar-SA. */
class DigitSystemTrialTest : BaseMyExpensesTest() {

    @get:Rule
    val permissions: TestRule = buildGrantPermissionRule()

    @After
    fun cleanUp() {
        shot("99_end")
        app.fixture.cleanup()
    }

    @Test
    fun digits() {
        unlock()
        app.fixture.setup(false, repository, plannerUtils, homeCurrency)
        prefHandler.putInt(PrefKey.CURRENT_VERSION, versionNumber)
        prefHandler.putInt(PrefKey.FIRST_INSTALL_VERSION, versionNumber)
        val split = prepareSplit(app.fixture.account1.id)

        showApp("10_default", split)
        assertThat(formatted()).containsMatch("[٠-٩]")

        choose(R.string.pref_digit_system_latin, "20_settings")
        assertThat(currentLocale().toLanguageTag()).endsWith("u-nu-latn")
        showApp("30_latin", split)
        assertThat(formatted()).containsMatch("[0-9]")
        assertThat(formatted()).doesNotContainMatch("[٠-٩]")

        choose(R.string.pref_digit_system_arabic_indic, "40_settings")
        assertThat(currentLocale().toLanguageTag()).endsWith("u-nu-arab")
        showApp("50_arabic_indic", split)
        assertThat(formatted()).containsMatch("[٠-٩]")

        choose(R.string.pref_digit_system_default, "60_settings")
        assertThat(currentLocale().toLanguageTag()).isEqualTo("ar-SA")
    }

    private fun formatted() = currencyFormatter.formatMoney(Money(homeCurrency, 123456))

    private fun currentLocale(): Locale {
        lateinit var locale: Locale
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { locale = it.resources.configuration.locales[0] }
        }
        return locale
    }

    private fun showApp(name: String, split: Long) {
        launch(app.fixture.account1.id)
        composeTestRule.waitUntil(20_000) {
            composeTestRule.onAllNodes(hasTestTag(TestTags.LIST)).fetchSemanticsNodes().isNotEmpty()
        }
        navigateToTransactions()
        shot("${name}_list")
        testScenario.close()
        tearDown()
        ActivityScenario.launch<ExpenseEdit>(
            Intent(targetContext, ExpenseEdit::class.java).putExtra(KEY_ROWID, split)
        ).use {
            Thread.sleep(3000)
            closeSoftKeyboard()
            shot("${name}_edit")
            onView(withIdAndParent(R.id.AmountEditText, R.id.Amount))
                .perform(replaceText("1234"))
            closeSoftKeyboard()
            shot("${name}_typed")
        }
    }

    private fun choose(@StringRes option: Int, name: String) {
        ActivityScenario.launch(PreferenceActivity::class.java).use {
            SettingsTest.navigateTo(
                R.string.pref_category_title_ui,
                R.string.pref_digit_system_title
            )
            shot("${name}_dialog")
            onView(withText(option)).inRoot(isDialog()).perform(click())
            Thread.sleep(3000)
            shot("${name}_chosen")
        }
    }

    private fun shot(name: String) {
        Thread.sleep(1500)
        val folder = File(targetContext.filesDir, "shots").apply { mkdirs() }
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .takeScreenshot(File(folder, "$name.png"), 0.5f, 90)
    }
}
