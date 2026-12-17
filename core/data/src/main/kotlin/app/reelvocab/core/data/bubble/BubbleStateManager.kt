package app.reelvocab.core.data.bubble

sealed interface BubbleState {
    data object Awake : BubbleState
    data object Sleeping : BubbleState
    data object Recording : BubbleState
    data object Hidden : BubbleState
}

class BubbleStateManager(initialState: BubbleState = BubbleState.Awake) {
    var state: BubbleState = initialState
        private set

    fun transitionToSleeping() {
        if (state == BubbleState.Awake) {
            state = BubbleState.Sleeping
        }
    }

    fun transitionToAwake() {
        if (state == BubbleState.Sleeping) {
            state = BubbleState.Awake
        }
    }

    fun transitionToRecording() {
        if (state == BubbleState.Awake) {
            state = BubbleState.Recording
        }
    }

    fun transitionToHidden() {
        state = BubbleState.Hidden
    }
}
