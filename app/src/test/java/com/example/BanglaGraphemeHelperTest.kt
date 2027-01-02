package com.example

import com.example.text.BanglaGraphemeHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class BanglaGraphemeHelperTest {

    @Test
    fun deleteLastCluster_removesConjunctsWholeWithoutOrphanHasanta() {
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster("ক্ষ"))
        assertEquals("অ", BanglaGraphemeHelper.deleteLastCluster("অক্ষ"))
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster("জ্ঞ"))
        assertEquals("বি", BanglaGraphemeHelper.deleteLastCluster("বিজ্ঞ"))
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster("ঞ্চ"))
        assertEquals("অ", BanglaGraphemeHelper.deleteLastCluster("অস্ত্র"))
        assertEquals("ত", BanglaGraphemeHelper.deleteLastCluster("তর্ক"))
        assertEquals("কা", BanglaGraphemeHelper.deleteLastCluster("কার্য"))
    }

    @Test
    fun deleteLastCluster_removesMatraNuktaAndModifiersWhole() {
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster("কি"))
        assertEquals("বাং", BanglaGraphemeHelper.deleteLastCluster("বাংলা"))
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster("হ্যাঁ"))
        // Decomposed ড + ় (nukta)
        assertEquals("ব", BanglaGraphemeHelper.deleteLastCluster("ব\u09A1\u09BC"))
        // Precomposed ড়
        assertEquals("ব", BanglaGraphemeHelper.deleteLastCluster("বড়"))
        assertEquals("হ", BanglaGraphemeHelper.deleteLastCluster("হয়"))
    }

    @Test
    fun deleteLastCluster_handlesFlagAndSurrogateEmojis() {
        // Bangladesh flag (two regional indicators)
        assertEquals("Hi ", BanglaGraphemeHelper.deleteLastCluster("Hi 🇧🇩"))
        assertEquals("Hi ", BanglaGraphemeHelper.deleteLastCluster("Hi 😀"))
        assertEquals("", BanglaGraphemeHelper.deleteLastCluster(""))
    }

    @Test
    fun nextClusterLength_stepsOverConjunctAndMatraClusters() {
        assertEquals(3, BanglaGraphemeHelper.nextClusterLength("ক্ষমা"))
        assertEquals(2, BanglaGraphemeHelper.nextClusterLength("কিরণ"))
        assertEquals(6, BanglaGraphemeHelper.nextClusterLength("স্ট্রং"))
        assertEquals(6, BanglaGraphemeHelper.nextClusterLength("স্ট্রোক"))
        assertEquals(0, BanglaGraphemeHelper.nextClusterLength(""))
    }
}
