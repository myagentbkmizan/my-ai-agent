package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLaunchCommandParserTest {
    @Test fun parsesCommonBengaliAndEnglishAppLaunches() {
        assertEquals("com.android.chrome", AppLaunchCommandParser.parse("ক্রোম খোলো")?.packageName)
        assertEquals("com.google.android.youtube", AppLaunchCommandParser.parse("Open YouTube")?.packageName)
        assertEquals("com.whatsapp", AppLaunchCommandParser.parse("হোয়াটসঅ্যাপ চালু করো")?.packageName)
    }

    @Test fun keepsUnknownAppNameForInstalledAppLookup() {
        assertEquals("Calculator", AppLaunchCommandParser.parse("Open Calculator")?.appName)
        assertNull(AppLaunchCommandParser.parse("স্ক্রিন বিশ্লেষণ করো"))
        assertNull(AppLaunchCommandParser.parse("open website https://example.com"))
        assertNull(AppLaunchCommandParser.parse(""))
    }
}
