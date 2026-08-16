package com.smritilens.re_lens.feature.faceRegistration

import com.smritilens.re_lens.core.model.CaptureAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistrationFlowReducerTest {

    private val allAngles = CaptureAngle.entries.toSet()

    private fun initial(
        personId: String = "person-1",
        personName: String = "Ada"
    ): FaceRegistrationUiState.Capture =
        RegistrationFlowReducer.initial(personId, personName)

    @Test
    fun `initial starts at front with empty progress`() {
        val state = initial()
        assertEquals(FaceCaptureStep.FRONT, state.currentStep)
        assertEquals(1, state.stepNumber)
        assertEquals(5, state.totalSteps)
        assertEquals(0, state.progress.completedSteps)
        assertEquals("person-1", state.personId)
        assertEquals("Ada", state.personName)
    }

    @Test
    fun `onNext is a no-op for an uncaptured angle`() {
        val state = initial()
        val next = RegistrationFlowReducer.onNext(state, emptySet(), emptyMap())
        assertEquals(state, next)
    }

    @Test
    fun `onNext advances when the current angle is captured`() {
        val state = initial()
        val next = RegistrationFlowReducer.onNext(
            state, setOf(CaptureAngle.FRONT), emptyMap()
        ) as FaceRegistrationUiState.Capture
        assertEquals(FaceCaptureStep.LEFT, next.currentStep)
        assertEquals(2, next.stepNumber)
        assertEquals(1, next.progress.completedSteps)
        assertEquals(5, next.totalSteps)
    }

    @Test
    fun `onNext advances across non-contiguous completed angles`() {
        val state = initial()
        val next = RegistrationFlowReducer.onNext(
            state, setOf(CaptureAngle.FRONT, CaptureAngle.RIGHT), emptyMap()
        ) as FaceRegistrationUiState.Capture
        assertEquals(FaceCaptureStep.LEFT, next.currentStep)
        assertEquals(2, next.stepNumber)
        assertEquals(2, next.progress.completedSteps)
    }

    @Test
    fun `onNext on the last step transitions to preview`() {
        val last = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.DOWN,
            stepNumber = 5,
            completedCount = 4
        )
        val paths = mapOf(
            CaptureAngle.FRONT to "a.jpg",
            CaptureAngle.LEFT to "b.jpg",
            CaptureAngle.RIGHT to "c.jpg",
            CaptureAngle.UP to "d.jpg",
            CaptureAngle.DOWN to "e.jpg"
        )
        val preview = RegistrationFlowReducer.onNext(last, allAngles, paths)
        assertTrue(preview is FaceRegistrationUiState.Preview)
        val items = (preview as FaceRegistrationUiState.Preview).previewItems
        assertEquals(FaceCaptureStep.ALL, items.map { it.step })
        assertEquals(paths.values.toList(), items.map { it.imagePath })
        assertEquals(5, preview.progress.completedSteps)
    }

    @Test
    fun `preview image path falls back to null for a missing capture`() {
        val last = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.DOWN,
            stepNumber = 5,
            completedCount = 4
        )
        val preview = RegistrationFlowReducer.onNext(last, allAngles, emptyMap())
        val items = (preview as FaceRegistrationUiState.Preview).previewItems
        assertTrue(items.all { it.imagePath == null })
    }

    @Test
    fun `onNext is a no-op once in preview`() {
        val last = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.DOWN,
            stepNumber = 5,
            completedCount = 4
        )
        val preview = RegistrationFlowReducer.onNext(last, allAngles, emptyMap())
        val again = RegistrationFlowReducer.onNext(preview, allAngles, emptyMap())
        assertSame(preview, again)
    }

    @Test
    fun `onBack is a no-op on the first step`() {
        val state = initial()
        val previous = RegistrationFlowReducer.onBack(state, setOf(CaptureAngle.FRONT))
        assertEquals(state, previous)
    }

    @Test
    fun `onBack moves to the previous step with live progress`() {
        val state = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.RIGHT,
            stepNumber = 3,
            completedCount = 2
        )
        val previous = RegistrationFlowReducer.onBack(state, setOf(CaptureAngle.FRONT, CaptureAngle.LEFT))
            as FaceRegistrationUiState.Capture
        assertEquals(FaceCaptureStep.LEFT, previous.currentStep)
        assertEquals(2, previous.stepNumber)
        assertEquals(2, previous.progress.completedSteps)
    }

    @Test
    fun `onBack is a no-op outside the wizard`() {
        val last = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.DOWN,
            stepNumber = 5,
            completedCount = 4
        )
        val preview = RegistrationFlowReducer.onNext(last, allAngles, emptyMap())
        assertEquals(preview, RegistrationFlowReducer.onBack(preview, allAngles))
    }

    @Test
    fun `resume jumps to the first uncaptured angle`() {
        val state = initial()
        val resumed = RegistrationFlowReducer.resumeToFirstUncaptured(
            state, setOf(CaptureAngle.FRONT)
        ) as FaceRegistrationUiState.Capture
        assertEquals(FaceCaptureStep.LEFT, resumed.currentStep)
        assertEquals(2, resumed.stepNumber)
        assertEquals(1, resumed.progress.completedSteps)
    }

    @Test
    fun `resume is a no-op when already positioned on the first uncaptured angle`() {
        val resumed = RegistrationFlowReducer.resumeToFirstUncaptured(
            initial(), setOf(CaptureAngle.FRONT)
        )
        val again = RegistrationFlowReducer.resumeToFirstUncaptured(
            resumed, setOf(CaptureAngle.FRONT)
        )
        assertEquals(resumed, again)
    }

    @Test
    fun `resume is a no-op when all angles are captured`() {
        val state = initial()
        val resumed = RegistrationFlowReducer.resumeToFirstUncaptured(state, allAngles)
        assertEquals(state, resumed)
    }

    @Test
    fun `resume is a no-op in preview`() {
        val last = RegistrationFlowReducer.captureState(
            personId = "p",
            personName = "Ada",
            step = FaceCaptureStep.DOWN,
            stepNumber = 5,
            completedCount = 4
        )
        val preview = RegistrationFlowReducer.onNext(last, allAngles, emptyMap())
        assertEquals(preview, RegistrationFlowReducer.resumeToFirstUncaptured(preview, emptySet()))
    }

    @Test
    fun `retake returns a fresh initial state`() {
        val state = RegistrationFlowReducer.retake("person-9", "Grace")
        assertEquals(FaceCaptureStep.FRONT, state.currentStep)
        assertEquals(1, state.stepNumber)
        assertEquals(0, state.progress.completedSteps)
        assertEquals("person-9", state.personId)
        assertEquals("Grace", state.personName)
    }
}
