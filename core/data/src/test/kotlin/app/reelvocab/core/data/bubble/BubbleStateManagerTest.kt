package app.reelvocab.core.data.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleStateManagerTest {
    @Test
    fun testInitialState() {
        val manager = BubbleStateManager()
        assertEquals(BubbleState.Awake, manager.state)
    }

    @Test
    fun testAwakeToSleepingAndBack() {
        val manager = BubbleStateManager()
        manager.transitionToSleeping()
        assertEquals(BubbleState.Sleeping, manager.state)

        manager.transitionToAwake()
        assertEquals(BubbleState.Awake, manager.state)
    }

    @Test
    fun testRecordingCannotSleepDirectly() {
        val manager = BubbleStateManager(BubbleState.Recording)
        manager.transitionToSleeping()
        assertEquals(BubbleState.Recording, manager.state)
    }
    
    @Test
    fun testAwakeToHidden() {
        val manager = BubbleStateManager()
        manager.transitionToHidden()
        assertEquals(BubbleState.Hidden, manager.state)
    }
}
