package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.ui.i18n.BilingualStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and firestore config exist in resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("E-Register", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `bilingual BDT currency formatting handles Bengali and English digits`() {
        assertEquals("৳ 1,250.50", BilingualStrings.formatBdt(125050L, AppLanguage.ENGLISH))
        assertEquals("৳ ১,২৫০.৫০", BilingualStrings.formatBdt(125050L, AppLanguage.BENGALI))
    }
}
