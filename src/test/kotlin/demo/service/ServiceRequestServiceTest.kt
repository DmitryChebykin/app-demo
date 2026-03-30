package demo.service

import demo.domain.RequestStatus
import demo.domain.ServiceRequest
import demo.repository.ServiceRequestRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyList
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@ExtendWith(MockitoExtension::class)
class ServiceRequestServiceTest {
    @Mock
    private lateinit var serviceRequestRepository: ServiceRequestRepository

    @Mock
    private lateinit var businessClockService: BusinessClockService

    @Mock
    private lateinit var dailyLimitService: DailyLimitService

    @Mock
    private lateinit var demoTransferService: DemoTransferService

    @InjectMocks
    private lateinit var serviceRequestService: ServiceRequestService

    private lateinit var testRequest: ServiceRequest
    private val testDate = LocalDate.of(2026, 3, 29)

    @BeforeEach
    fun setUp() {
        testRequest =
            ServiceRequest(
                id = UUID.randomUUID(),
                externalId = "DEMO-test-123",
                flowType = "ZIP_UPLOAD",
                status = RequestStatus.NEW,
                payload = """{"test": "data"}""",
                sendAttempts = 0,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
                businessDate = testDate,
            )
    }

    @Test
    fun `createRequest создаёт новую заявку`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(serviceRequestRepository.save(any(ServiceRequest::class.java)))
            .thenReturn(testRequest)

        val result = serviceRequestService.createRequest("ZIP_UPLOAD", """{"test": "data"}""")

        assertNotNull(result)
        assertEquals("ZIP_UPLOAD", result.flowType)
        assertEquals(RequestStatus.NEW, result.status)
        verify(serviceRequestRepository).save(any(ServiceRequest::class.java))
    }

    @Test
    fun `createBatch создаёт указанное количество заявок`() {
        `when`(businessClockService.getCurrentDate()).thenReturn(testDate)
        `when`(serviceRequestRepository.saveAll(anyList()))
            .thenReturn(listOf(testRequest, testRequest, testRequest))

        val result = serviceRequestService.createBatch(3, "ZIP_UPLOAD")

        assertEquals(3, result.size)
        verify(serviceRequestRepository).saveAll(anyList())
    }

    @Test
    fun `getRequest возвращает заявку по ID`() {
        val requestId = testRequest.id!!
        `when`(serviceRequestRepository.findById(requestId))
            .thenReturn(Optional.of(testRequest))

        val result = serviceRequestService.getRequest(requestId)

        assertNotNull(result)
        assertEquals(testRequest.id, result?.id)
    }

    @Test
    fun `getRequest возвращает null для несуществующей заявки`() {
        val requestId = UUID.randomUUID()
        `when`(serviceRequestRepository.findById(requestId))
            .thenReturn(Optional.empty())

        val result = serviceRequestService.getRequest(requestId)

        assertTrue(result == null)
    }

    @Test
    fun `markReadyToSend обновляет статус заявки`() {
        val requestId = testRequest.id!!

        serviceRequestService.markReadyToSend(requestId)

        verify(serviceRequestRepository)
            .updateStatus(requestId, RequestStatus.READY_TO_SEND, null)
    }

    @Test
    fun `markSending обновляет статус заявки`() {
        val requestId = testRequest.id!!

        serviceRequestService.markSending(requestId)

        verify(serviceRequestRepository)
            .updateStatus(requestId, RequestStatus.SENDING, null)
    }

    @Test
    fun `markWaitingLimit обновляет статус заявки`() {
        val requestId = testRequest.id!!

        serviceRequestService.markWaitingLimit(requestId)

        verify(serviceRequestRepository)
            .updateStatus(requestId, RequestStatus.WAITING_DAILY_LIMIT, null)
    }

    @Test
    fun `getStatistics возвращает статистику по статусам`() {
        `when`(serviceRequestRepository.countByStatus(RequestStatus.NEW)).thenReturn(10)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.VALIDATING)).thenReturn(3)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.ENRICHING)).thenReturn(2)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.READY_TO_SEND)).thenReturn(7)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.WAITING_DAILY_LIMIT)).thenReturn(1)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.SENDING)).thenReturn(4)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.SENT)).thenReturn(5)
        `when`(serviceRequestRepository.countByStatus(RequestStatus.SEND_FAILED)).thenReturn(2)

        val result = serviceRequestService.getStatistics()

        assertNotNull(result)
        assertEquals(10L, result["NEW"])
        assertEquals(3L, result["VALIDATING"])
        assertEquals(2L, result["ENRICHING"])
        assertEquals(7L, result["READY_TO_SEND"])
        assertEquals(1L, result["WAITING_DAILY_LIMIT"])
        assertEquals(4L, result["SENDING"])
        assertEquals(5L, result["SENT"])
        assertEquals(2L, result["SEND_FAILED"])
    }
}
