package org.totschnig.myexpenses.test.screenshots

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.hasTestTag
import androidx.core.app.LocaleManagerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.assertTrue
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
        prepareSplit(app.fixture.account1.id)

        // existing language setting, without the digit system
        viaBack("90_language_ar") { it.setLanguage("ar") }
        viaBack("91_language_default") { it.setLanguage("default") }
        viaBack("92_digits_latin") { it.setDigitSystem("latn") }
        viaBack("93_digits_default") { it.setDigitSystem("default") }
        app.registerActivityLifecycleCallbacks(direction)
        viaBack("94_fixed_latin") { it.setDigitSystem("latn") }
        viaBack("95_fixed_default") { it.setDigitSystem("default") }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private val problems = mutableListOf<String>()

    private fun language(value: String) {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity { it.setLanguage(value) }
            Thread.sleep(3000)
        }
    }

    private fun resumed() = AtomicReference<Activity>().also { result ->
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            result.set(
                ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).firstOrNull()
            )
        }
    }.get()

    private val direction = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            activity.window.decorView.layoutDirection =
                TextUtils.getLayoutDirectionFromLocale(activity.resources.configuration.locales[0])
        }
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityResumed(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        override fun onActivityDestroyed(activity: Activity) {}
    }

    private fun describe(name: String) {
        val top = resumed()
        println(
            "DIGITS $name | ${top?.javaClass?.simpleName}" +
                " | locales ${top?.resources?.configuration?.locales?.toLanguageTags()}" +
                " | config rtl ${top?.resources?.configuration?.layoutDirection == 1}" +
                " | app rtl ${app.resources.configuration.layoutDirection == 1}" +
                " | view rtl ${top?.window?.decorView?.layoutDirection == 1}" +
                " | money ${formatted()}"
        )
    }

    private fun viaBack(name: String, change: (PreferenceActivity) -> Unit) {
        launch(app.fixture.account1.id)
        Thread.sleep(4000)
        val main = resumed()
        describe("$name before")
        main.runOnUiThread { main.startActivity(Intent(main, PreferenceActivity::class.java)) }
        Thread.sleep(3000)
        val settings = resumed() as PreferenceActivity
        settings.runOnUiThread { change(settings) }
        Thread.sleep(4000)
        describe("$name settings")
        shot("${name}_settings")
        repeat(3) {
            if (resumed()?.javaClass != main.javaClass) {
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
                Thread.sleep(3000)
            }
        }
        composeTestRule.waitUntil(30_000) {
            composeTestRule.onAllNodes(hasTestTag(TestTags.LIST)).fetchSemanticsNodes().isNotEmpty()
        }
        navigateToTransactions()
        describe("$name back")
        shot("${name}_main")
        testScenario.close()
        tearDown()
    }

    private fun state(name: String, tag: String, digits: Regex?) {
        ActivityScenario.launch(PreferenceActivity::class.java).use { scenario ->
            scenario.onActivity {
                println(
                    "DIGITS $name" +
                        " | activity " + it.resources.configuration.locales.toLanguageTags() +
                        " | application " + app.resources.configuration.locales.toLanguageTags() +
                        " | system " + Resources.getSystem().configuration.locales.toLanguageTags() +
                        " | compatSystem " + LocaleManagerCompat.getSystemLocales(it).toLanguageTags() +
                        " | requested " + AppCompatDelegate.getApplicationLocales().toLanguageTags() +
                        " | default " + Locale.getDefault().toLanguageTag() +
                        " | preferred " + app.userPreferredLocale.toLanguageTag() +
                        " | money " + formatted() +
                        " | fresh " + NumberFormat.getInstance(app.userPreferredLocale).format(1234)
                )
                // below Android 13 the app reads the new locale when its main screen is recreated
                val settled = name.endsWith("app") || Build.VERSION.SDK_INT >= 33
                val found = (
                    if (settled) app.userPreferredLocale else it.resources.configuration.locales[0]
                    ).toLanguageTag()
                if (found != tag) problems += "$name: locale $found, expected $tag"
                if (settled && digits != null && !digits.matches(formatted().filter(Char::isDigit))) {
                    problems += "$name: ${formatted()}"
                }
            }
        }
    }

    private fun formatted() = currencyFormatter.formatMoney(Money(homeCurrency, 123456))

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
            .takeScreenshot(File(folder, "$name.png"), 0.35f, 90)
    }

    companion object {
        val LATIN = Regex("[0-9]+")
        val ARABIC = Regex("[\u0660-\u0669]+")
    }
}
