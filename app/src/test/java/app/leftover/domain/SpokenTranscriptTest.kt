package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTranscriptTest {
    private fun after(vararg heard: String) = SpokenTranscript().apply { heard.forEach(::hear) }.text

    /** Found on a real phone: three entries said with pauses, and only "chai 30" was left. */
    @Test fun everyPhraseIsKeptWhenThePhoneStartsOverAfterAPause() {
        assertEquals("zomato ₹240, uber ₹180, chai ₹30", after("zomato", "zomato 240", "zomato ₹240", "", "uber", "uber 180", "uber ₹180", "chai", "chai ₹30", "chai ₹30"))
        assertEquals("dinner, 840", after("dinner", "840"))
        assertEquals("chai 30, samosa 30", after("chai 30", "samosa", "samosa 30"))
    }

    @Test fun oneSentenceStaysOneSentence() {
        assertEquals("spent 180 on coffee today", after("spent", "spent 180", "spent 180 on", "spent 180 on coffee today", "spent 180 on coffee today"))
    }

    @Test fun aBetterHearingReplacesTheFirstGuess() {
        assertEquals("auto 120", after("go to", "go to 120", "auto 120"))
        assertEquals("chai 30", after("chai", "try 30", "chai 30"))
        assertEquals("auto 120", after("auto 100", "auto 120"))
    }

    @Test fun aFinalAnswerWithEverythingIsNotDoubled() {
        assertEquals("zomato 240 uber 180 chai 30", after("zomato 240", "uber 180", "chai 30", "zomato 240 uber 180 chai 30"))
    }

    @Test fun nothingHeardIsNothing() { assertEquals("", after("", " ")) }
}
