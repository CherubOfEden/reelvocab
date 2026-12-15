package app.reelvocab.core.data.bubble

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureMenuTest {

    private val allModes = CaptureMode.entries.toList()

    @Test
    fun `groupCaptureModes puts every mode in the expected section`() {
        val groups = groupCaptureModes(allModes)

        assertEquals(
            listOf(
                CaptureMode.SmartCopy,
                CaptureMode.SmartOk,
                CaptureMode.GuidedLines,
                CaptureMode.QuickWords,
            ),
            groups[MenuGroup.Words],
        )
        assertEquals(
            listOf(CaptureMode.Video, CaptureMode.Audio),
            groups[MenuGroup.Record],
        )
        assertEquals(
            listOf(CaptureMode.Dictionary, CaptureMode.CaptureSettings),
            groups[MenuGroup.More],
        )
    }

    @Test
    fun `groupCaptureModes keeps only the provided modes in each section`() {
        val groups = groupCaptureModes(
            listOf(
                CaptureMode.QuickWords,
                CaptureMode.Audio,
                CaptureMode.SmartOk,
            ),
        )

        assertEquals(
            listOf(CaptureMode.SmartOk, CaptureMode.QuickWords),
            groups[MenuGroup.Words],
        )
        assertEquals(listOf(CaptureMode.Audio), groups[MenuGroup.Record])
        assertEquals(emptyList<CaptureMode>(), groups[MenuGroup.More])
    }

    @Test
    fun `groupCaptureModes returns all three sections even when empty`() {
        val groups = groupCaptureModes(emptyList())

        assertEquals(MenuGroup.entries.toSet(), groups.keys)
        assertEquals(emptyList<CaptureMode>(), groups[MenuGroup.Words])
        assertEquals(emptyList<CaptureMode>(), groups[MenuGroup.Record])
        assertEquals(emptyList<CaptureMode>(), groups[MenuGroup.More])
    }

    @Test
    fun `sleeping bubble ignores the tap for both settings`() {
        for (tap in BubbleTap.entries) {
            for (mode in CaptureMode.entries) {
                assertEquals(
                    TapAction.DoNothing,
                    resolveTapAction(tap, mode, BubbleState.Sleeping),
                )
            }
        }
    }

    @Test
    fun `recording bubble opens the menu for both settings`() {
        for (tap in BubbleTap.entries) {
            for (mode in CaptureMode.entries) {
                assertEquals(
                    TapAction.OpenMenu,
                    resolveTapAction(tap, mode, BubbleState.Recording),
                )
            }
        }
    }

    @Test
    fun `awake bubble opens the menu when setting is open menu`() {
        for (mode in CaptureMode.entries) {
            assertEquals(
                TapAction.OpenMenu,
                resolveTapAction(BubbleTap.OpenMenu, mode, BubbleState.Awake),
            )
        }
    }

    @Test
    fun `awake bubble launches the default mode when setting is start default mode`() {
        for (mode in CaptureMode.entries) {
            assertEquals(
                TapAction.LaunchMode(mode),
                resolveTapAction(BubbleTap.StartDefaultMode, mode, BubbleState.Awake),
            )
        }
    }

    @Test
    fun `every state and setting combination resolves deterministically`() {
        val expected = mapOf(
            (BubbleState.Sleeping to BubbleTap.OpenMenu) to TapAction.DoNothing,
            (BubbleState.Sleeping to BubbleTap.StartDefaultMode) to TapAction.DoNothing,
            (BubbleState.Recording to BubbleTap.OpenMenu) to TapAction.OpenMenu,
            (BubbleState.Recording to BubbleTap.StartDefaultMode) to TapAction.OpenMenu,
            (BubbleState.Awake to BubbleTap.OpenMenu) to TapAction.OpenMenu,
            (BubbleState.Awake to BubbleTap.StartDefaultMode) to
                TapAction.LaunchMode(CaptureMode.Video),
        )
        for (state in listOf(BubbleState.Awake, BubbleState.Sleeping, BubbleState.Recording)) {
            for (tap in BubbleTap.entries) {
                assertEquals(
                    expected.getValue(state to tap),
                    resolveTapAction(tap, CaptureMode.Video, state),
                )
            }
        }
    }

    @Test
    fun `settings storage values round trip`() {
        for (tap in BubbleTap.entries) {
            assertEquals(tap, BubbleTap.fromStorage(tap.storage))
        }
        for (mode in CaptureMode.entries) {
            assertEquals(mode, CaptureMode.fromStorage(mode.storage))
        }
        assertEquals(BubbleTap.OpenMenu, BubbleTap.fromStorage("unknown"))
        assertEquals(null, CaptureMode.fromStorage("unknown"))
    }

    @Test
    fun `parseMenuModes returns canonical order and ignores unknown values`() {
        assertEquals(
            listOf(CaptureMode.Video, CaptureMode.Dictionary, CaptureMode.SmartCopy),
            parseMenuModes("video, dictionary, smart_copy, unknown, video"),
        )
    }

    @Test
    fun `encodeMenuModes writes canonical storage order`() {
        assertEquals(
            "smart_copy,video,dictionary",
            encodeMenuModes(listOf(CaptureMode.Dictionary, CaptureMode.Video, CaptureMode.SmartCopy)),
        )
    }

    @Test
    fun `menu modes round trip through storage`() {
        val modes = listOf(CaptureMode.QuickWords, CaptureMode.Audio, CaptureMode.CaptureSettings)
        assertEquals(modes.sortedBy { it.ordinal }, parseMenuModes(encodeMenuModes(modes)))
    }
}
