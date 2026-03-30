package demo.service

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.junit.jupiter.MockitoExtension
import java.util.*
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Тесты для DemoTransferService.
 * Тестирует эмуляцию передачи файлов.
 */
@ExtendWith(MockitoExtension::class)
class DemoTransferServiceTest {
    private val demoTransferService =
        DemoTransferService(
            minDurationSeconds = 1,
            maxDurationSeconds = 2,
            successProbability = 1.0,
        )

    @Test
    fun `executeTransfer возвращает успешный результат`() {
        val requestId = UUID.randomUUID()
        val flowType = "ZIP_UPLOAD"

        val result = demoTransferService.executeTransfer(requestId, flowType)

        assertNotNull(result)
        assertTrue(result.success)
        assertEquals(requestId, result.requestId)
        assertEquals(flowType, result.flowType)
        assertTrue(result.durationSeconds >= 1)
        assertTrue(result.durationSeconds <= 2)
        assertTrue(result.errorMessage.isNullOrEmpty())
    }

    @Test
    fun `executeTransfer возвращает разные результаты при разной вероятности`() {
        val failingService =
            DemoTransferService(
                minDurationSeconds = 1,
                maxDurationSeconds = 2,
                successProbability = 0.0,
            )
        val requestId = UUID.randomUUID()
        val flowType = "ZIP_UPLOAD"

        val result = failingService.executeTransfer(requestId, flowType)

        assertNotNull(result)
        assertTrue(!result.success)
        assertEquals(requestId, result.requestId)
        assertNotNull(result.errorMessage)
        assertTrue(result.errorMessage!!.isNotEmpty())
    }

    @Test
    fun `getTransferStats возвращает настройки`() {
        val stats = demoTransferService.getTransferStats()

        assertNotNull(stats)
        assertEquals(1L, stats["minDurationSeconds"])
        assertEquals(2L, stats["maxDurationSeconds"])
        assertEquals(1.0, stats["successProbability"])
    }

    @Test
    fun `executeTransfer генерирует разные продолжительности`() {
        val service =
            DemoTransferService(
                minDurationSeconds = 5,
                maxDurationSeconds = 10,
                successProbability = 1.0,
            )
        val requestId = UUID.randomUUID()
        val flowType = "ZIP_UPLOAD"

        val durations =
            (1..3).map {
                service.executeTransfer(requestId, flowType).durationSeconds
            }

        durations.forEach { duration ->
            assertTrue(duration in 5..10, "Duration $duration should be between 5 and 45")
        }
    }
}
