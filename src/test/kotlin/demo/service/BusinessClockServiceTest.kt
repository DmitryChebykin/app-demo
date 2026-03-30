package demo.service

import demo.domain.BusinessClock
import demo.repository.BusinessClockRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Тесты для BusinessClockService.
 * Тестирует управление бизнес-датой.
 */
@ExtendWith(MockitoExtension::class)
class BusinessClockServiceTest {
    @Mock
    private lateinit var businessClockRepository: BusinessClockRepository

    @InjectMocks
    private lateinit var businessClockService: BusinessClockService

    private lateinit var testClock: BusinessClock

    @BeforeEach
    fun setUp() {
        testClock =
            BusinessClock(
                id = 1,
                flowDate = LocalDate.of(2026, 3, 29),
                updatedAt = LocalDateTime.now(),
            )
    }

    @Test
    fun `getCurrentDate возвращает текущую дату из репозитория`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)

        val result = businessClockService.getCurrentDate()

        assertEquals(LocalDate.of(2026, 3, 29), result)
    }

    @Test
    fun `getCurrentDate создаёт новую дату если не существует`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(null)
        `when`(businessClockRepository.save(any<BusinessClock>())).thenReturn(testClock)

        val result = businessClockService.getCurrentDate()

        assertNotNull(result)
    }

    @Test
    fun `setDate изменяет бизнес-дату`() {
        val newDate = LocalDate.of(2026, 3, 30)
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)

        businessClockService.setDate(newDate)

        verify(businessClockRepository).setBusinessDate(eq(newDate), any<LocalDateTime>())
    }

    @Test
    fun `shiftForward сдвигает дату на указанное количество дней`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)

        businessClockService.shiftForward(5)

        verify(businessClockRepository).shiftBusinessDateForward(eq(5L), any<LocalDateTime>())
    }

    @Test
    fun `reset сбрасывает на системную дату`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)
        `when`(businessClockRepository.resetBusinessDate(any())).thenReturn(1)

        businessClockService.reset()

        verify(businessClockRepository).resetBusinessDate(any())
    }

    @Test
    fun `getCurrentDateString возвращает строку в формате YYYY-MM-DD`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)

        val result = businessClockService.getCurrentDateString()

        assertEquals("2026-03-29", result)
    }

    @Test
    fun `getBusinessClock возвращает объект BusinessClock`() {
        `when`(businessClockRepository.getCurrentBusinessDate()).thenReturn(testClock)

        val result = businessClockService.getBusinessClock()

        assertEquals(testClock, result)
    }
}
