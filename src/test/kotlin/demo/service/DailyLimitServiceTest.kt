package demo.service

import demo.domain.DailyLimit
import demo.repository.AppToggleRepository
import demo.repository.DailyLimitRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers.any
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for DailyLimitService.
 * Tests logic for working with daily limits.
 */
@ExtendWith(MockitoExtension::class)
class DailyLimitServiceTest {
    @Mock
    private lateinit var dailyLimitRepository: DailyLimitRepository

    @Mock
    private lateinit var appToggleRepository: AppToggleRepository

    @Mock
    private lateinit var businessClockService: BusinessClockService

    @InjectMocks
    private lateinit var dailyLimitService: DailyLimitService

    private lateinit var testLimit: DailyLimit
    private val testDate = LocalDate.of(2026, 3, 29)

    @BeforeEach
    fun setUp() {
        testLimit =
            DailyLimit(
                limitDate = testDate,
                flowType = "ZIP_UPLOAD",
                maxCount = 300,
                successCount = 50,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )
    }

    @Test
    fun `acquireSlot returns true when slot available`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(testLimit)
        `when`(dailyLimitRepository.acquireSlot(testDate, "ZIP_UPLOAD")).thenReturn(1)

        val result = dailyLimitService.acquireSlot("ZIP_UPLOAD")

        assertTrue(result)
    }

    @Test
    fun `acquireSlot returns false when limit exhausted`() {
        testLimit =
            DailyLimit(
                limitDate = testDate,
                flowType = "ZIP_UPLOAD",
                maxCount = 300,
                successCount = 300,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(testLimit)
        `when`(dailyLimitRepository.acquireSlot(testDate, "ZIP_UPLOAD")).thenReturn(0)

        val result = dailyLimitService.acquireSlot("ZIP_UPLOAD")

        assertFalse(result)
    }

    @Test
    fun `acquireSlot creates limit if not exists`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "NEW_TYPE"))
            .thenReturn(null)
        `when`(appToggleRepository.findByToggleKey("daily.limit.default.NEW_TYPE"))
            .thenReturn(null)
        `when`(dailyLimitRepository.save(any(DailyLimit::class.java)))
            .thenReturn(
                DailyLimit(
                    limitDate = testDate,
                    flowType = "NEW_TYPE",
                    maxCount = 300,
                    successCount = 0,
                    createdAt = LocalDateTime.now(),
                    updatedAt = LocalDateTime.now(),
                ),
            )
        `when`(dailyLimitRepository.acquireSlot(testDate, "NEW_TYPE")).thenReturn(1)

        val result = dailyLimitService.acquireSlot("NEW_TYPE")

        assertTrue(result)
    }

    @Test
    fun `releaseSlot decreases counter on error`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.releaseSlot(testDate, "ZIP_UPLOAD")).thenReturn(1)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(
                DailyLimit(
                    limitDate = testDate,
                    flowType = "ZIP_UPLOAD",
                    maxCount = 300,
                    successCount = 49,
                    createdAt = LocalDateTime.now(),
                    updatedAt = LocalDateTime.now(),
                ),
            )

        dailyLimitService.releaseSlot("ZIP_UPLOAD")

        verify(dailyLimitRepository).releaseSlot(testDate, "ZIP_UPLOAD")
    }

    @Test
    fun `getLimitInfo returns limit info`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(testLimit)

        val result = dailyLimitService.getLimitInfo("ZIP_UPLOAD")

        assertEquals(testLimit, result)
        assertEquals(300, result?.maxCount)
        assertEquals(50, result?.successCount)
    }

    @Test
    fun `hasAvailableSlot returns true when slots available`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(testLimit)

        val result = dailyLimitService.hasAvailableSlot("ZIP_UPLOAD")

        assertTrue(result)
    }

    @Test
    fun `hasAvailableSlot returns false when limit exhausted`() {
        testLimit =
            DailyLimit(
                limitDate = testDate,
                flowType = "ZIP_UPLOAD",
                maxCount = 300,
                successCount = 300,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
            )
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDateAndFlowType(testDate, "ZIP_UPLOAD"))
            .thenReturn(testLimit)

        val result = dailyLimitService.hasAvailableSlot("ZIP_UPLOAD")

        assertFalse(result)
    }

    @Test
    fun `getAllLimitsForCurrentDate returns all limits`() {
        val limits =
            listOf(
                testLimit,
                DailyLimit(
                    limitDate = testDate,
                    flowType = "OTHER_TYPE",
                    maxCount = 300,
                    successCount = 10,
                    createdAt = LocalDateTime.now(),
                    updatedAt = LocalDateTime.now(),
                ),
            )
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(dailyLimitRepository.findByLimitDate(testDate)).thenReturn(limits)

        val result = dailyLimitService.getAllLimitsForCurrentDate()

        assertEquals(2, result.size)
    }
}
